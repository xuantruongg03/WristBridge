package io.github.xuantruongg03.wristbridge.nova;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.location.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import androidx.activity.ComponentActivity;
import androidx.core.content.FileProvider;
import io.github.xuantruongg03.wristbridge.R;
import io.github.xuantruongg03.wristbridge.nova.Route.Point;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import org.maplibre.android.MapLibre;
import org.maplibre.android.annotations.*;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.*;
import org.maplibre.android.maps.*;

@SuppressWarnings("deprecation")
public final class MapActivity extends ComponentActivity implements LocationListener {
  private final Planner planner = new Planner();
  private final GoogleLayer googleLayer = new GoogleLayer(planner);
  private int loadToken;

  private GoogleTiles google() {
    return nav == null ? null : nav.maps.google();
  }

  void useGoogle(String key) {
    if (nav == null) {
      toast("Đang mở dịch vụ bản đồ");
      return;
    }
    try {
      GoogleTiles session = key.isEmpty() ? null : GoogleLayer.session(this, key);
      googleLayer.detach();
      nav.maps.google(session);
      refresh();
      load();
    } catch (Exception invalid) {
      toast("Chưa thể mở phiên Google Maps");
    }
  }

  private String shared = "", vietKey = "", routesKey = "";
  private boolean googleRouting;
  private List<Route> alternatives = java.util.Collections.emptyList();

  // Keep selection across a configuration change, never serialize keys or Google geometry.
  private record Preview(
      String key,
      List<Route> routes,
      Route selected,
      Point from,
      Point to,
      String label,
      String start,
      String mode,
      long gps) {}

  @Override
  public Object onRetainCustomNonConfigurationInstance() {
    return googleRouting && route != null
        ? new Preview(
            routesKey,
            alternatives,
            route,
            origin,
            destination,
            target,
            fromLabel,
            profile,
            gpsFixTime)
        : null;
  }

  private String fromLabel = "";
  private boolean following = true, serviceReady;
  private boolean quickSearch, openS5;
  private long gpsFixTime;
  private Future<?> pendingRoute;
  private static final int FROM_GPS = 18, START = 19, EXPORT = 20;

  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private final Handler main = new Handler(Looper.getMainLooper());
  private int generation, captureId;
  private boolean rendered, visible, ready, waitingGps, takingPicture;
  private boolean redrawRoute;
  private Point origin, destination;
  private final List<Point> via = new ArrayList<>();
  private Route route;
  private String target = "", profile = "motorcycle", pendingGpx;
  private LocationManager location;
  private MapView view;
  private MapLibreMap map;
  private Marker current;
  private NavigationService nav;
  private final ServiceConnection connection =
      new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName c, IBinder binder) {
          nav = ((NavigationService.Local) binder).get();
          nav.callback = MapActivity.this::progress;
          nav.link.listener = MapActivity.this::deviceStatus;
          deviceStatus(nav.link.status);
          serviceReady = true;
          if (openS5) connectMap();
          if (google() != null && map != null) load();
          if (quickSearch && !active() && destination == null) planner.openSearch();
          quickSearch = false;
          if (!shared.isEmpty()) {
            if (!active()) planner.shared(shared);
            else toast("Dừng chỉ đường trước khi đổi tuyến");
            shared = "";
          }
          if (active()) {
            invalidatePlan();
            syncTrip();
            draw(true);
          } else if (destination != null
              && route == null
              && pendingRoute == null
              && !waitingGps
              && simulation == null) {
            plan();
          }
          refresh();
        }

        @Override
        public void onServiceDisconnected(ComponentName c) {
          nav = null;
          serviceReady = false;
          if (planner.getGoogle()) load();
          planner.setConnected(false);
          refresh();
        }
      };

  @Override
  public void onCreate(Bundle state) {
    super.onCreate(state);
    MapLibre.getInstance(getApplicationContext());
    location = getSystemService(LocationManager.class);
    quickSearch = state == null && getIntent().getBooleanExtra("search", false);
    view = new MapView(this);
    planner.mount(this, view);
    getWindow()
        .setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    profile = getSharedPreferences("planner", MODE_PRIVATE).getString("mode", "motorcycle");
    if (getLastCustomNonConfigurationInstance() instanceof Preview savedTrip) {
      googleRouting = true;
      routesKey = savedTrip.key;
      alternatives = savedTrip.routes;
      route = savedTrip.selected;
      via.addAll(route.stops);
      origin = savedTrip.from;
      destination = savedTrip.to;
      target = savedTrip.label;
      fromLabel = savedTrip.start;
      profile = savedTrip.mode;
      gpsFixTime = savedTrip.gps;
    } else if (state != null && !state.getBoolean("temporaryProvider", false)) {
      origin = parse(state.getString("from"));
      String[] saved = state.getStringArray("via");
      if (saved != null)
        for (String stop : saved) {
          Point p = parse(stop);
          if (p != null) via.add(p);
        }
      destination = parse(state.getString("to"));
      target = state.getString("label", "");
      profile = state.getString("profile", profile);
      fromLabel = state.getString("fromLabel", "");
      gpsFixTime = state.getLong("gpsFixTime", 0);
    } else if (state == null) readIntent(getIntent());
    refresh();
    view.onCreate(state);
    view.addOnDidFailLoadingMapListener(
        error -> {
          ready = false;
          planner.setMapError(true);
        });
    view.addOnDidFinishRenderingFrameListener(
        (full, frame, draw) -> {
          if (full) rendered = true;
        });
    view.getMapAsync(
        m -> {
          map = m;
          map.addOnCameraIdleListener(googleLayer::refresh);
          map.addOnCameraMoveStartedListener(
              reason -> {
                rendered = false;
                if ((active() || simulation != null) && reason == 1) following = false;
              });
          map.getUiSettings().setAttributionEnabled(false);
          map.getUiSettings().setLogoEnabled(false);
          map.getUiSettings().setCompassMargins(dp(12), dp(76), dp(12), 0);
          view.addOnLayoutChangeListener(
              (v, l, t, r, b, ol, ot, or, ob) -> {
                if (r > l
                    && b > t
                    && (r - l != or - ol || b - t != ob - ot)
                    && route != null
                    && !active()
                    && simulation == null)
                  view.post(
                      () -> {
                        if (!isDestroyed()
                            && ready
                            && !active()
                            && simulation == null
                            && route != null) fitRoute();
                      });
              });
          if (state == null)
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(21.0285, 105.8542), 12));
          map.addOnMapLongClickListener(
              p -> {
                Point pin = new Point(p.getLatitude(), p.getLongitude());
                select(pin.display(), pin.display(), planner.getPickingOrigin());
                planner.setPickingOrigin(false);
                return true;
              });
          load();
        });
    bindService(new Intent(this, NavigationService.class), connection, BIND_AUTO_CREATE);
  }

  void load() {
    planner.setMapError(false);
    if (map == null) return;
    ready = false;
    rendered = false;
    googleLayer.detach();
    int request = ++loadToken;
    GoogleTiles session = google();
    map.setStyle(
        session != null || googleRouting
            ? new Style.Builder().fromJson(GoogleLayer.BASE)
            : satellite()
                ? new Style.Builder().fromJson(SatelliteStyle.JSON)
                : new Style.Builder().fromUri(WatchRenderer.STYLE),
        s -> {
          if (request != loadToken || isDestroyed() || google() != session) return;
          ready = true;
          googleLayer.attach(map, s, session);
          draw(!active() && simulation == null);
          if (visible && simulation != null)
            showPosition(simulation.location(), simulation.course(), true);
          refresh();
        });
  }

  private void readIntent(Intent intent) {
    if (intent.getBooleanExtra("openS5", false)) {
      openS5 = true;
      if (serviceReady) connectMap();
      return;
    }
    String text = intent.getStringExtra("shared");
    if (text != null && canChange()) {
      if (serviceReady) planner.shared(text);
      else shared = text;
      return;
    }
    Point p = parse(intent.getStringExtra("destination"));
    if (p != null && canChange()) {
      destination = p;
      target = p.display();
      changed();
    }
  }

  @Override
  protected void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    readIntent(intent);
  }

  @Override
  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    view.onSaveInstanceState(b);
    if (googleRouting) {
      b.putBoolean("temporaryProvider", true);
      return;
    }
    if (origin != null) b.putString("from", origin.display());
    String[] saved = new String[via.size()];
    for (int i = 0; i < saved.length; i++) saved[i] = via.get(i).display();
    b.putStringArray("via", saved);
    if (destination != null) b.putString("to", destination.display());
    b.putBoolean("temporaryProvider", !vietKey.isEmpty());
    b.putString("label", target);
    b.putString("profile", profile);
    b.putString("fromLabel", fromLabel);
    b.putLong("gpsFixTime", gpsFixTime);
  }

  @Override
  protected void onStart() {
    super.onStart();
    view.onStart();
  }

  @Override
  protected void onResume() {
    super.onResume();
    visible = true;
    view.onResume();
    googleLayer.show(true);
    if (redrawRoute) draw(false);
    refresh();
  }

  @Override
  protected void onPause() {
    visible = false;
    googleLayer.show(false);
    view.onPause();
    super.onPause();
  }

  @Override
  protected void onStop() {
    stopPreview();
    cancelGps();
    view.onStop();
    super.onStop();
  }

  @Override
  public void onLowMemory() {
    super.onLowMemory();
    view.onLowMemory();
  }

  @Override
  protected void onDestroy() {
    stopPreview();
    generation++;
    worker.shutdownNow();
    main.removeCallbacksAndMessages(null);
    if (nav != null) {
      nav.callback = null;
      nav.link.listener = null;
    }
    unbindService(connection);
    loadToken++;
    googleLayer.destroy();
    view.onDestroy();
    super.onDestroy();
  }

  static Point parse(String input) {
    String point = Coordinates.parse(input);
    if (point == null) return null;
    String[] parts = point.split(",");
    return new Point(Double.parseDouble(parts[0]), Double.parseDouble(parts[1]));
  }

  private boolean active() {
    return nav != null && nav.active();
  }

  private boolean canChange() {
    if (simulation != null) {
      toast("Dừng mô phỏng trước khi đổi tuyến");
      return false;
    }
    if (active()) {
      toast("Dừng chỉ đường trước khi đổi tuyến");
      return false;
    }
    return true;
  }

  private void invalidatePlan() {
    sampleRequested = false;
    generation++;
    if (pendingRoute != null) pendingRoute.cancel(true);
    pendingRoute = null;
    planner.setError("");
    planner.setBusy("");
  }

  private void changed() {
    if (nav != null && !active()) nav.maps.invalidate();
    invalidatePlan();
    alternatives = java.util.Collections.emptyList();
    route = null;
    draw(true);
    refresh();
    if (serviceReady && destination != null) plan();
  }

  private void deviceStatus(String msg) {
    planner.setDevice(msg);
    planner.setPreparing(nav != null && nav.maps.preparing());
    planner.setMirroring(nav != null && nav.mirroring);
    planner.setConnected(nav != null && nav.link.connected());
    planner.setSeconds(nav == null ? 0 : nav.maps.seconds());
  }

  private void refresh() {
    planner.setGoogle(google() != null);
    planner.setGoogleRouting(googleRouting);
    planner.setAlternatives(alternatives);
    planner.setSatellite(satellite());
    planner.setActive(active());
    planner.setRoadText(active() ? nav.roadText : "");
    planner.setMirroring(nav != null && nav.mirroring);
    planner.setPreparing(nav != null && nav.maps.preparing());
    planner.setViet(!vietKey.isEmpty());
    planner.setLocating(waitingGps);
    planner.setOrigin(origin == null ? "" : fromLabel.isEmpty() ? origin.display() : fromLabel);
    planner.setTarget(destination == null ? "" : target);
    planner.setViaCount(via.size());
    planner.setProfile(profile);
    planner.setPreferDistance(
        getSharedPreferences("planner", 0).getBoolean("preferDistance", true));
    planner.setRoute(route);
    planner.setGuidance(active() ? nav.guidance : "");
    planner.setRemaining(
        active()
            ? Route.distance(Math.max(0, route.length - Math.max(0, nav.guide.progress)))
            : "");
    planner.setBusy(
        waitingGps
            ? getString(R.string.gps_pending)
            : pendingRoute != null ? "Đang tính tuyến…" : "");
  }

  void importDirections(List<String> points, String startName, String endName, String mode) {
    if (!canChange() || points.size() < 2 || points.size() > 5) return;
    List<Point> parsed = new ArrayList<>();
    for (String value : points) {
      Point p = parse(value);
      if (p == null && (!parsed.isEmpty() || !value.isEmpty())) return;
      parsed.add(p);
    }
    cancelGps();
    origin = parsed.remove(0);
    destination = parsed.remove(parsed.size() - 1);
    via.clear();
    via.addAll(parsed);
    fromLabel = origin == null ? "" : startName;
    target = endName;
    gpsFixTime = 0;
    if (!mode.isEmpty()) profile = mode;
    changed();
  }

  void clearStops() {
    if (!canChange()) return;
    via.clear();
    changed();
  }

  void select(String point, String name, boolean from) {
    if (!canChange()) return;
    Point p = parse(point);
    if (p == null) return;
    cancelGps();
    String label = name.isEmpty() ? p.display() : name;
    if (from) {
      fromLabel = label;
      origin = p;
      gpsFixTime = 0;
    } else {
      via.clear();
      target = label;
      destination = p;
    }
    changed();
  }

  void swap() {
    if (!canChange() || waitingGps || origin == null || destination == null) return;
    java.util.Collections.reverse(via);
    Point tmp = origin;
    String label = gpsFixTime > 0 ? tmp.display() : fromLabel;
    gpsFixTime = 0;
    fromLabel = target;
    origin = destination;
    target = label.isEmpty() ? tmp.display() : label;
    destination = tmp;
    changed();
  }

  void reset() {
    if (!canChange()) return;
    cancelGps();
    via.clear();
    destination = origin = null;
    fromLabel = target = "";
    gpsFixTime = 0;
    planner.setPickingOrigin(false);
    changed();
  }

  void mode(String selected) {
    if (!canChange() || profile.equals(selected)) return;
    profile = selected;
    getSharedPreferences("planner", MODE_PRIVATE).edit().putString("mode", profile).apply();
    changed();
  }

  void overview() {
    following = false;
    if (ready && route != null) fitRoute();
  }

  private void fitRoute() {
    if (view.getWidth() <= 0 || view.getHeight() <= 0) return;
    LatLngBounds.Builder bounds = new LatLngBounds.Builder();
    for (Point p : route.points) bounds.include(latLng(p));
    if (view.getHeight() > dp(210) && view.getWidth() > dp(230))
      map.moveCamera(
          CameraUpdateFactory.newLatLngBounds(bounds.build(), dp(42), dp(93), dp(62), dp(46)));
    else
      map.moveCamera(
          CameraUpdateFactory.newLatLngBounds(
              bounds.build(), Math.min(dp(32), Math.min(view.getWidth(), view.getHeight()) / 5)));
  }

  private LatLng latLng(Point p) {
    return new LatLng(p.lat, p.lon);
  }

  private Icon pin(int color) {
    int d = dp(26);
    Bitmap image = Bitmap.createBitmap(d, d, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(image);
    Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
    brush.setColor(0x37031d36);
    c.drawCircle(d / 2f, d / 2f, d * .49f, brush);
    brush.setColor(Color.WHITE);
    c.drawCircle(d / 2f, d / 2f, d * .43f, brush);
    brush.setColor(color);
    c.drawCircle(d / 2f, d / 2f, d * .32f, brush);
    return IconFactory.getInstance(this).fromBitmap(image);
  }

  private void draw(boolean fit) {
    if (!ready) return;
    redrawRoute = false;
    map.clear();
    current = null;
    if (route != null) {
      List<LatLng> line = new ArrayList<>();
      for (Point p : route.points) line.add(latLng(p));
      map.addPolyline(new PolylineOptions().addAll(line).color(0xfff8ffff).width(9));
      map.addPolyline(new PolylineOptions().addAll(line).color(0xff165ae1).width(5));
      if (fit) fitRoute();
    }
    if (origin != null)
      map.addMarker(
          new MarkerOptions().position(latLng(origin)).icon(pin(0xff088d7e)).title("Điểm đi"));
    int number = 0;
    for (Point stop : via)
      map.addMarker(
          new MarkerOptions()
              .position(latLng(stop))
              .icon(pin(0xffff9d00))
              .title("Điểm dừng " + (++number)));
    if (destination != null)
      map.addMarker(
          new MarkerOptions().position(latLng(destination)).icon(pin(0xffec582e)).title(target));
    if (route == null && fit) {
      Point focus = destination != null ? destination : origin;
      if (focus != null) map.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng(focus), 15));
    }
  }

  void saved(boolean save) {
    places(save ? destination : null);
  }

  private void places(Point p) {
    Intent intent = new Intent(this, MainActivity.class);
    if (p != null) intent.putExtra("prefill", p.display());
    startActivity(intent);
  }

  void priority(boolean distance) {
    if (!canChange()
        || route == null
        || route.google
        || !route.vietKey.isEmpty()
        || pendingRoute != null) return;
    getSharedPreferences("planner", 0).edit().putBoolean("preferDistance", distance).apply();
    Route next = distance ? route.shortest : route.fastest;
    if (next == route) {
      refresh();
      return;
    }
    if (nav != null) nav.maps.invalidate();
    invalidatePlan();
    alternatives = java.util.Collections.emptyList();
    route = null;
    draw(true);
    plan(next);
  }

  void plan() {
    plan(null);
  }

  private void plan(Route candidate) {
    if (simulation != null
        || active()
        || destination == null
        || !serviceReady
        || waitingGps
        || pendingRoute != null) return;
    planner.setError("");
    if (origin == null || (gpsFixTime > 0 && SystemClock.elapsedRealtime() - gpsFixTime > 90000)) {
      locate();
      return;
    }
    if (!via.isEmpty()
        && !vietKey.isEmpty()
        && (profile.equals("car") || profile.equals("motorcycle"))) {
      planner.setError(
          "Tuyến có điểm dừng cần nguồn mặc định. Đổi nguồn trong Tùy chọn hoặc bỏ điểm dừng.");
      refresh();
      return;
    }
    if (via.isEmpty() && origin.distance(destination) < 20) {
      planner.setError("Hai điểm quá gần nhau. Chọn điểm khác.");
      return;
    }
    final boolean requestGoogle = googleRouting;
    final String apiKey = routesKey;
    if (requestGoogle && apiKey.isEmpty()) {
      planner.setError("Nhập lại khóa Google Routes trong Tùy chọn tuyến.");
      refresh();
      return;
    }
    int token = ++generation;
    Point a = origin, b = destination;
    List<Point> stops = new ArrayList<>(via);
    String selected = profile;
    String key = (profile.equals("car") || profile.equals("motorcycle")) ? vietKey : "";
    pendingRoute =
        worker.submit(
            () -> {
              try {
                List<Route> options =
                    requestGoogle
                        ? GoogleRoutes.fetch(getApplicationContext(), apiKey, a, b, selected, stops)
                        : java.util.Collections.emptyList();
                Route result =
                    requestGoogle
                        ? Services.prepare(getApplicationContext(), options.get(0), selected)
                        : candidate == null
                            ? Services.plan(getApplicationContext(), a, b, selected, key, stops)
                            : Services.prepare(getApplicationContext(), candidate, selected);
                main.post(
                    () -> {
                      if (token != generation || isFinishing() || active()) return;
                      pendingRoute = null;
                      alternatives = options;
                      route = result;
                      draw(true);
                      refresh();
                      if (sampleRequested) {
                        sampleRequested = false;
                        simulate();
                      }
                    });
              } catch (Exception e) {
                main.post(
                    () -> {
                      if (token != generation || isFinishing()) return;
                      pendingRoute = null;
                      sampleRequested = false;
                      planner.setError(
                          requestGoogle
                              ? GoogleRoutes.message(e)
                              : !key.isEmpty()
                                  ? "VIETMAP chưa trả tuyến. Kiểm tra khóa hoặc đổi nguồn trong Tùy"
                                      + " chọn."
                                  : getString(
                                      e instanceof Route.Motorway
                                          ? R.string.motorway
                                          : R.string.busy));
                      refresh();
                    });
              }
            });
    refresh();
  }

  void primary() {
    if (simulation != null) return;
    if (active()) {
      nav.end();
      draw(true);
    } else if (route == null) plan();
    else if (access(START)) begin();
  }

  private void begin() {
    if (nav == null || route == null || simulation != null) return;
    cancelGps();
    try {
      generation++;
      following = true;
      nav.begin(route, profile, destination);
      refresh();
    } catch (RuntimeException e) {
      toast("Cần bật GPS và cấp quyền vị trí chính xác.");
    }
  }

  private boolean access(int code) {
    List<String> ask = new ArrayList<>();
    if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
        != PackageManager.PERMISSION_GRANTED) {
      ask.add(Manifest.permission.ACCESS_COARSE_LOCATION);
      ask.add(Manifest.permission.ACCESS_FINE_LOCATION);
    }
    if (code == START
        && Build.VERSION.SDK_INT >= 33
        && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) ask.add(Manifest.permission.POST_NOTIFICATIONS);
    if (ask.isEmpty()) return true;
    requestPermissions(ask.toArray(new String[0]), code);
    return false;
  }

  @Override
  public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
    super.onRequestPermissionsResult(code, permissions, results);
    if (code == 32) {
      if (results.length > 0
          && java.util.Arrays.stream(results).allMatch(i -> i == PackageManager.PERMISSION_GRANTED))
        mirror();
      else toast("Cần quyền Bluetooth và thông báo để chuyển chỉ dẫn.");
      return;
    }
    if (code == 31) {
      if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) testAlert();
      return;
    }
    if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
        != PackageManager.PERMISSION_GRANTED) {
      planner.setError("Cần quyền GPS. Chạm điểm đi để nhập thủ công.");
      refresh();
      return;
    }
    if (code == START) begin();
    else if (code == FROM_GPS) locate();
  }

  @SuppressLint("MissingPermission")
  void locate() {
    if (simulation != null) {
      following = true;
      previewTick();
      return;
    }
    if (active()) {
      following = true;
      if (ready && current != null)
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(current.getPosition(), 16));
      return;
    }
    if (waitingGps) return;
    invalidatePlan();
    refresh();
    if (!access(FROM_GPS)) return;
    if (!location.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
      planner.setError("Bật GPS hoặc chạm điểm đi để nhập thủ công.");
      return;
    }
    cancelGps();
    waitingGps = true;
    route = null;
    draw(false);
    refresh();
    Location recent = location.getLastKnownLocation(LocationManager.GPS_PROVIDER);
    if (recent != null
        && recent.hasAccuracy()
        && SystemClock.elapsedRealtimeNanos() - recent.getElapsedRealtimeNanos() < 10000000000L) {
      onLocationChanged(recent);
      if (!waitingGps) return;
    }
    location.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this);
    if (location.isProviderEnabled(LocationManager.NETWORK_PROVIDER))
      location.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 1000, 0, this);
    main.postDelayed(noGps, 30000);
  }

  private final Runnable noGps =
      () -> {
        cancelGps();
        planner.setError("Chưa có GPS. Chạm điểm đi để chọn thủ công.");
        refresh();
      };

  private void cancelGps() {
    main.removeCallbacks(noGps);
    if (waitingGps) {
      location.removeUpdates(this);
      waitingGps = false;
    }
  }

  @Override
  public void onLocationChanged(Location location) {
    if (!waitingGps
        || location.getAccuracy() > 75
        || SystemClock.elapsedRealtimeNanos() - location.getElapsedRealtimeNanos() > 30000000000L)
      return;
    cancelGps();
    gpsFixTime = SystemClock.elapsedRealtime();
    fromLabel = "Vị trí của bạn";
    origin = new Point(location.getLatitude(), location.getLongitude());
    changed();
  }

  @Override
  public void onProviderEnabled(String p) {}

  @Override
  public void onProviderDisabled(String p) {}

  @Override
  public void onStatusChanged(String p, int s, Bundle b) {}

  private void syncTrip() {
    route = nav.guide.route;
    if (googleRouting != route.google) {
      googleRouting = route.google;
      alternatives =
          route.google
              ? java.util.Collections.singletonList(route)
              : java.util.Collections.emptyList();
      routesKey = "";
      vietKey = "";
      load();
    }
    via.clear();
    via.addAll(route.stops);
    if (!route.vietKey.isEmpty()) vietKey = route.vietKey;
    origin = route.points.get(0);
    if (destination != nav.trip.destination
        && (destination == null
            || destination.distance(nav.trip.destination) > 1
            || target.isEmpty())) {
      target = nav.trip.destination.display();
    }
    destination = nav.trip.destination;
    profile = nav.trip.profile;
  }

  private void progress(Point fix) {
    if (active() && route != nav.guide.route) {
      syncTrip();
      redrawRoute = true;
      if (visible) draw(false);
    }
    refresh();
    if (!active() && "Đã đến đích".equals(nav.guidance)) planner.setGuidance(nav.guidance);
    if (active() && fix != null) showPosition(fix, nav.direction(), false);
    else if (simulation == null) planner.setCompass("");
  }

  private RouteSimulation simulation;
  private final Runnable playback = this::previewTick;
  private boolean sampleRequested;
  private final Icon[] directions = new Icon[16];

  private Icon directionPin(double heading) {
    if (!Double.isFinite(heading)) return pin(0xff155ce3);
    int slot =
        Math.floorMod((int) Math.round((heading - map.getCameraPosition().bearing) / 22.5), 16);
    if (directions[slot] != null) return directions[slot];
    int size = dp(44);
    Bitmap icon = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(icon);
    c.scale(size / 44f, size / 44f);
    c.rotate(slot * 22.5f, 22, 22);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    android.graphics.Path arrow = new android.graphics.Path();
    arrow.moveTo(22, 3);
    arrow.lineTo(36, 36);
    arrow.lineTo(22, 30);
    arrow.lineTo(8, 36);
    arrow.close();
    p.setColor(0xff0968ef);
    c.drawPath(arrow, p);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(3f);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setColor(Color.WHITE);
    c.drawPath(arrow, p);
    return directions[slot] = IconFactory.getInstance(this).fromBitmap(icon);
  }

  private static String courseLabel(double bearing) {
    if (!Double.isFinite(bearing)) return "";
    return new String[] {"Bắc", "Đông Bắc", "Đông", "Đông Nam", "Nam", "Tây Nam", "Tây", "Tây Bắc"}
            [(int) Math.round(bearing / 45) % 8]
        + " · "
        + (Math.round(bearing) % 360)
        + "°";
  }

  private void showPosition(Point fix, double bearing, boolean trial) {
    if (!visible || fix == null || !ready) return;
    planner.setCompass(courseLabel(bearing));
    Icon icon = directionPin(bearing);
    if (current == null)
      current =
          map.addMarker(
              new MarkerOptions()
                  .position(latLng(fix))
                  .icon(icon)
                  .title(trial ? "Mô phỏng" : "Bạn"));
    else {
      current.setPosition(latLng(fix));
      if (current.getIcon() != icon) current.setIcon(icon);
    }
    if (following)
      map.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng(fix), trial ? 15.5 : 16));
  }

  boolean satellite() {
    return getSharedPreferences("planner", MODE_PRIVATE).getBoolean("satellite", true);
  }

  void toggleSatellite() {
    if (google() != null) {
      useGoogle("");
      return;
    }
    if (googleRouting) {
      toast("Bật nền Google Maps trong Tùy chọn tuyến để xem ảnh vệ tinh.");
      return;
    }
    boolean enable = !satellite();
    var prefs =
        getSharedPreferences("planner", MODE_PRIVATE).edit().putBoolean("satellite", enable);
    if (enable) prefs.putInt("mapLayer", 0);
    prefs.apply();
    styleChanged();
    load();
  }

  void sample() {
    if (!canChange() || nav == null || nav.mirroring || waitingGps || pendingRoute != null) return;
    if (route != null) {
      simulate();
      return;
    }
    // Explicit city pair. Neither endpoint nor playback consults LocationManager.
    via.clear();
    origin = new Point(10.7721, 106.6980);
    fromLabel = "Chợ Bến Thành";
    destination = new Point(10.7867, 106.7056);
    target = "Thảo Cầm Viên";
    gpsFixTime = 0;
    changed();
    sampleRequested = !googleRouting;
  }

  void simulate() {
    if (nav == null
        || active()
        || simulation != null
        || route == null
        || nav.mirroring
        || nav.maps.preparing()
        || !visible) return;
    following = true;
    simulation = new RouteSimulation(route, profile, SystemClock.elapsedRealtime());
    nav.maps.begin(route);
    planner.setSimulating(true);
    previewTick();
  }

  void previewToggle() {
    if (simulation == null) return;
    simulation.toggle(SystemClock.elapsedRealtime());
    previewTick();
  }

  void previewSpeed() {
    if (simulation == null) return;
    simulation.speedUp(SystemClock.elapsedRealtime());
    previewTick();
  }

  void previewSeek(float fraction) {
    if (simulation == null) return;
    simulation.seek(simulation.route.length * fraction, SystemClock.elapsedRealtime());
    resyncPreview();
  }

  void previewNext() {
    if (simulation == null) return;
    simulation.approach(SystemClock.elapsedRealtime());
    resyncPreview();
  }

  private void resyncPreview() {
    following = true;
    if (nav != null && !active()) nav.maps.pause();
    previewTick();
  }

  private void previewTick() {
    main.removeCallbacks(playback);
    RouteSimulation s = simulation;
    if (s == null) return;
    if (!visible || nav == null || active() || nav.mirroring) {
      stopPreview();
      return;
    }
    long now = SystemClock.elapsedRealtime();
    s.tick(now);
    Point pos = s.location();
    double bearing = s.course();
    WatchTurns.Prompt prompt = s.prompt();
    planner.setFraction((float) (s.cursor.progress / s.route.length));
    planner.setPaused(s.paused);
    planner.setMultiplier(s.rate);
    planner.setTrialCue(s.text());
    planner.setTrialRoad(prompt.road.display());
    planner.setTrialRemaining(Route.distance(s.route.length - s.cursor.progress));
    showPosition(pos, bearing, true);
    if (s.cursor.arrived) {
      nav.maps.pause();
      if (nav.link.connected()) nav.link.turn("Mô phỏng · Đã đến đích");
      return;
    }
    if (nav.link.connected()) {
      nav.link.turn(prompt, false);
      nav.maps.fix(
          s.route,
          pos,
          now,
          (float) (s.speed * s.rate),
          bearing,
          s.left(),
          s.cursor.progress,
          true,
          true);
    }
    main.postDelayed(playback, s.paused ? 2500 : 1000);
  }

  void stopPreview() {
    sampleRequested = false;
    main.removeCallbacks(playback);
    if (simulation == null) return;
    simulation = null;
    planner.setSimulating(false);
    planner.setCompass("");
    if (nav != null && !active() && !nav.mirroring) {
      nav.maps.pause();
      nav.link.turn("Đã dừng mô phỏng");
    }
    following = true;
    draw(true);
    refresh();
  }

  void markHere() {
    if (active() || destination == null) return;
    SharedPreferences saved = getSharedPreferences("road_marks", MODE_PRIVATE);
    String id = destination.display();
    String[] labels = {
      "Camera tốc độ",
      "Camera đèn đỏ",
      "Đường sắt",
      "Biển dừng",
      "Gờ giảm tốc",
      "Xóa điểm cá nhân gần nhất (30 m)"
    };
    Point at = destination;
    new AlertDialog.Builder(this)
        .setTitle("Ghi trên máy · " + id)
        .setItems(
            labels,
            (dialog, i) -> {
              if (i == 5) {
                String nearest = null;
                double best = 30;
                for (String k : saved.getAll().keySet()) {
                  Point p = parse(k);
                  if (p != null && p.distance(at) < best) {
                    best = p.distance(at);
                    nearest = k;
                  }
                }
                if (nearest == null) {
                  toast("Không có điểm cá nhân trong 30 m.");
                  return;
                }
                saved.edit().remove(nearest).apply();
                toast("Đã xóa cảnh báo cá nhân.");
              } else {
                if (!saved.contains(id) && saved.getAll().size() >= 300) {
                  toast("Đã đủ 300 điểm cá nhân.");
                  return;
                }
                saved.edit().putInt(id, i + 1).apply();
                toast("Đã lưu tại đích cho lần tính tuyến sau.");
              }
            })
        .setNegativeButton("Hủy", null)
        .show();
  }

  void chooseGoogle(Route next) {
    if (!canChange()
        || pendingRoute != null
        || !googleRouting
        || next == route
        || !alternatives.contains(next)) return;
    if (nav != null) nav.maps.invalidate();
    int token = ++generation;
    String mode = profile;
    pendingRoute =
        worker.submit(
            () -> {
              try {
                Services.prepare(getApplicationContext(), next, mode);
                main.post(
                    () -> {
                      if (token != generation || isFinishing() || active()) return;
                      pendingRoute = null;
                      route = next;
                      draw(true);
                      refresh();
                    });
              } catch (Exception ignored) {
                main.post(
                    () -> {
                      if (token != generation || isFinishing()) return;
                      pendingRoute = null;
                      planner.setError("Chưa thể mở tuyến đã chọn.");
                      refresh();
                    });
              }
            });
    refresh();
  }

  void routesProvider(String key) {
    if (!canChange() || !GoogleTiles.validKey(key)) return;
    vietKey = "";
    routesKey = key;
    googleRouting = true;
    route = null;
    load();
    changed();
  }

  void provider(String key) {
    if (!canChange() || (!googleRouting && key.equals(vietKey))) return;
    if (googleRouting) {
      googleRouting = false;
      routesKey = "";
      route = null;
      load();
    }
    vietKey = key;
    changed();
  }

  void mirror() {
    if (simulation != null || active() || nav == null || !nav.link.connected()) return;
    if (nav.mirroring) {
      nav.end();
      refresh();
      return;
    }
    ComponentName service =
        new ComponentName(this, io.github.xuantruongg03.wristbridge.AlertListener.class);
    boolean granted;
    if (Build.VERSION.SDK_INT >= 27)
      granted =
          getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(service);
    else
      granted =
          androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(this)
              .contains(getPackageName());
    if (!granted) {
      toast("Bật quyền đọc thông báo cho WristBridge rồi quay lại bật Google Maps.");
      try {
        startActivity(new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
      } catch (ActivityNotFoundException ignored) {
        toast("Mở quyền truy cập thông báo trong Cài đặt.");
      }
      return;
    }
    ArrayList<String> permissions = new ArrayList<>();
    if (Build.VERSION.SDK_INT >= 31
        && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
            != PackageManager.PERMISSION_GRANTED)
      permissions.add(Manifest.permission.BLUETOOTH_CONNECT);
    if (Build.VERSION.SDK_INT >= 33
        && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED)
      permissions.add(Manifest.permission.POST_NOTIFICATIONS);
    if (!permissions.isEmpty()) {
      requestPermissions(permissions.toArray(new String[0]), 32);
      return;
    }
    try {
      nav.mirror();
      refresh();
      toast("Bắt đầu chỉ đường trong Google Maps và mở Bản đồ trên S5.");
    } catch (RuntimeException e) {
      toast("Chưa thể chuyển chỉ dẫn. Kiểm tra quyền Bluetooth.");
    }
  }

  void preload() {
    if (google() != null || googleRouting) return;
    if (simulation != null || active() || nav == null || nav.mirroring || route == null) return;
    nav.maps.preload(route);
    deviceStatus(nav.link.status);
  }

  void styleChanged() {
    if (nav != null) nav.maps.configure(nav.maps.seconds());
    refresh();
  }

  private void connectMap() {
    if (nav == null) return;
    openS5 = false;
    planner.openWatch();
    if (nav.link.connected()) nav.link.openMap();
    else nav.link.connect(this, true);
    deviceStatus(nav.link.status);
  }

  void watchLink() {
    if (nav == null) return;
    if (nav.link.connected()) {
      nav.link.close();
    } else nav.link.connect(this, true);
    deviceStatus(nav.link.status);
  }

  void interval(int seconds) {
    if (nav == null || !nav.link.connected()) return;
    nav.setWatchInterval(seconds);
    deviceStatus(nav.link.status);
  }

  void openMap() {
    if (nav != null && nav.link.connected()) nav.link.openMap();
  }

  void testTurn() {
    if (!getSharedPreferences("planner", 0).getBoolean("turnHaptics", true)) {
      toast("Bật Rung theo hướng rẽ để thử");
      return;
    }
    if (active() || simulation != null || nav != null && nav.mirroring) {
      toast("Dừng chỉ đường trước khi thử mũi tên");
      return;
    }
    if (nav == null || !nav.link.connected()) {
      toast("Kết nối và mở bản đồ trong WristKit trên S5 trước");
      return;
    }
    new AlertDialog.Builder(this)
        .setTitle("Thử rung và mũi tên S5")
        .setItems(
            new String[] {
              "Rẽ trái · 1 nhịp", "Rẽ phải · 2 nhịp", "Vòng xuyến · 3 nhịp", "Quay đầu · 4 nhịp"
            },
            (d, i) -> {
              if (nav != null && !active() && nav.link.connected()) {
                nav.link.turn(WatchTurns.sample(i), true);
                toast("Kiểm tra mũi tên và rung trên S5");
              }
            })
        .setNegativeButton("Hủy", null)
        .show();
  }

  @SuppressLint("MissingPermission")
  void testAlert() {
    if (Build.VERSION.SDK_INT >= 33
        && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {
      requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 31);
      return;
    }
    NotificationManager n = getSystemService(NotificationManager.class);
    if (!n.areNotificationsEnabled()) {
      toast("Bật thông báo WristBridge trong Android");
      return;
    }
    n.notify(
        55,
        new Notification.Builder(this, "guidance")
            .setContentTitle("↱ 150 m · Rẽ phải")
            .setSmallIcon(R.drawable.turn)
            .setContentText("WristBridge · Thử chỉ dẫn")
            .setTimeoutAfter(18000)
            .build());
    if (!active() && nav != null && nav.link.connected()) nav.link.turn("Thử · 150 m nữa rẽ phải");
    toast("Hãy kiểm tra đồng hồ");
  }

  void snapshot() {
    if (googleRouting || google() != null || satellite()) {
      toast("Chuyển sang nền đường phố để lưu ảnh thủ công.");
      return;
    }
    if (nav == null || !nav.link.connected()) {
      if (nav != null) nav.link.connect(this);
      return;
    }
    if (!ready || !rendered) {
      toast("Đợi bản đồ tải xong");
      return;
    }
    if (takingPicture || nav.link.busy()) {
      toast("Đang gửi ảnh");
      return;
    }
    XiaomiLink channel = nav.link;
    takingPicture = true;
    int epoch = channel.session();
    int capture = ++captureId;
    main.postDelayed(
        () -> {
          if (capture == captureId && takingPicture) {
            takingPicture = false;
            captureId++;
            deviceStatus(getString(R.string.capture_timeout));
          }
        },
        8000);
    deviceStatus(getString(R.string.capturing));
    map.snapshot(
        bitmap -> {
          if (capture != captureId) return;
          takingPicture = false;
          if (isDestroyed() || !channel.connected() || epoch != channel.session()) return;
          if (bitmap == null) {
            toast("Không lấy được ảnh bản đồ");
            return;
          }
          int side = Math.min(bitmap.getWidth(), bitmap.getHeight());
          Bitmap square =
              Bitmap.createBitmap(
                  bitmap,
                  (bitmap.getWidth() - side) / 2,
                  (bitmap.getHeight() - side) / 2,
                  side,
                  side);
          Bitmap copy = Bitmap.createScaledBitmap(square, 480, 480, true);
          ByteArrayOutputStream out = new ByteArrayOutputStream();
          for (int quality : new int[] {85, 73, 59, 44, 30}) {
            out.reset();
            if (!copy.compress(Bitmap.CompressFormat.JPEG, quality, out)) {
              toast("Lỗi nén ảnh");
              return;
            }
            if (out.size() <= 672 * 64) break;
          }
          channel.image(out.toByteArray());
        });
  }

  void info() {
    if (googleRouting) {
      new AlertDialog.Builder(this)
          .setTitle("Google Maps · Google Routes")
          .setMessage(
              (google() == null ? "Sơ đồ tuyến, chưa bật nền Google Maps." : googleLayer.credit())
                  + "\n\n"
                  + "Tuyến và chỉ dẫn từ Google Maps. Cảnh báo riêng từ OpenStreetMap và các điểm"
                  + " bạn đã thêm. Khi lệch tuyến, ứng dụng giữ đường đã chọn. Muốn tìm đường mới,"
                  + " dừng chỉ đường rồi chọn lại vị trí GPS.\n\n"
                  + "Hãy tuân thủ biển báo thực tế. Có thể phát sinh phí Google Cloud.")
          .setPositiveButton("Đóng", null)
          .show();
      return;
    }
    if (google() != null) {
      new AlertDialog.Builder(this)
          .setTitle("Google Maps · Nguồn ảnh")
          .setMessage(
              googleLayer.credit()
                  + "\n\n"
                  + "Ảnh và nhãn đường từ Google Maps Platform. Tuyến riêng do WristBridge tính qua"
                  + " Valhalla, OSRM hoặc VIETMAP. Cảnh báo từ OpenStreetMap và các điểm bạn"
                  + " thêm.\n\n"
                  + "Khi bật, vùng bản đồ của điện thoại và S5 được gửi đến Google, cả khi dẫn"
                  + " đường nền. Không tải trước hoặc lưu thủ công. Chạm nút Google Maps để tắt và"
                  + " quên khóa.")
          .setPositiveButton("Đóng", null)
          .show();
      return;
    }
    new AlertDialog.Builder(this)
        .setTitle("Bản đồ WristBridge")
        .setMessage(
            SatelliteStyle.ATTRIBUTION
                + "\n"
                + "https://maps.eox.at · CC BY-NC-SA 4.0. Ảnh năm 2025 đã phủ đường phố và chỉ dẫn,"
                + " chỉ dùng phi thương mại. Nền vệ tinh gửi vùng bản đồ tới EOX.\n\n"
                + "MapLibre · OpenFreeMap · © OpenMapTiles · © OpenStreetMap contributors (ODbL)."
                + " Tải bản đồ trực tuyến theo vùng bạn xem. Từ khóa tìm kiếm được gửi đến Photon."
                + " Hai điểm được gửi đến Valhalla cho xe máy hoặc OSRM cho phương tiện khác.\n\n"
                + "Khi lệch tuyến, vị trí GPS và điểm đến được gửi lại để tìm đường, cả khi khóa"
                + " màn hình. XMS chỉ gửi cho đồng hồ bạn chọn. Ảnh tự động được dọn sau phiên. Ảnh"
                + " lưu thủ công vẫn giữ lại. GPX chứa toàn bộ tọa độ tuyến.\n\n"
                + "Giới hạn tốc độ và cảnh báo Việt Nam từ OSM qua Geofabrik, ODbL 1.0. Dữ liệu"
                + " chưa đầy đủ. Nếu chọn VIETMAP, tọa độ và khóa tạm thời được gửi đến dịch vụ"
                + " Route v4 của VIETMAP. Google Maps chỉ chuyển điểm đến hoặc nội dung chỉ dẫn qua"
                + " thông báo trong phiên bạn bật.\n\n"
                + "Hãy tuân theo biển báo và dừng xe trước khi thao tác.")
        .setPositiveButton("Đóng", null)
        .setNegativeButton(
            "Giấy phép ảnh",
            (d, i) -> {
              try {
                startActivity(
                    new Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://cloudless.eox.at/license-non-commercial")));
              } catch (ActivityNotFoundException e) {
                toast("cloudless.eox.at");
              }
            })
        .setNeutralButton(
            "Bản quyền",
            (d, i) -> {
              try {
                startActivity(
                    new Intent(
                        Intent.ACTION_VIEW, Uri.parse("https://www.openstreetmap.org/copyright")));
              } catch (ActivityNotFoundException e) {
                toast("openstreetmap.org/copyright");
              }
            })
        .show();
  }

  void copyRoute(int format, boolean openZepp) {
    if (googleRouting) {
      toast("Tuyến Google chỉ dùng trong phiên dẫn đường.");
      return;
    }
    Route selected = route;
    if (selected == null) return;
    worker.execute(
        () -> {
          String track =
              switch (format) {
                case 3 -> ZeppTrack.detailed(selected);
                case 2 -> ZeppTrack.guide(selected);
                default -> ZeppTrack.encode(selected.points);
              };
          main.post(
              () -> {
                if (isDestroyed() || isFinishing() || route != selected) return;
                ClipData clip = ClipData.newPlainText("Tuyến WristBridge", track);
                if (Build.VERSION.SDK_INT >= 33) {
                  PersistableBundle flags = new PersistableBundle();
                  flags.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true);
                  clip.getDescription().setExtras(flags);
                }
                getSystemService(ClipboardManager.class).setPrimaryClip(clip);
                toast("Đã sao chép tọa độ. Dán vào cài đặt WristBridge trong Zepp.");
                if (openZepp) {
                  Intent zepp =
                      getPackageManager()
                          .getLaunchIntentForPackage("com.huami.watch.hmwatchmanager");
                  if (zepp != null)
                    try {
                      startActivity(zepp);
                    } catch (android.content.ActivityNotFoundException ignored) {
                    }
                }
              });
        });
  }

  void export(boolean share) {
    if (route == null) {
      toast("Tìm tuyến trước khi xuất");
      return;
    }
    if (googleRouting) {
      toast("Tuyến Google chỉ dùng trong phiên dẫn đường.");
      return;
    }
    Route selected = route;
    worker.execute(
        () -> {
          String xml = selected.gpx();
          main.post(
              () -> {
                if (isDestroyed() || isFinishing() || route != selected) return;
                try {
                  if (share) {
                    File dir = new File(getCacheDir(), "routes");
                    if (!dir.exists() && !dir.mkdirs()) throw new IOException();
                    File f = new File(dir, "WristNova-" + System.currentTimeMillis() + ".gpx");
                    File[] old = dir.listFiles();
                    if (old != null)
                      for (File item : old)
                        if (System.currentTimeMillis() - item.lastModified() > 3600000L)
                          item.delete();
                    try (OutputStream stream = new FileOutputStream(f)) {
                      stream.write(xml.getBytes(StandardCharsets.UTF_8));
                    }
                    Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".exports", f);
                    Intent send =
                        new Intent(Intent.ACTION_SEND)
                            .setType("application/gpx+xml")
                            .putExtra(Intent.EXTRA_STREAM, uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(send, "Chia sẻ GPX · Chọn Zepp nếu có"));
                  } else {
                    pendingGpx = xml;
                    startActivityForResult(
                        new Intent(Intent.ACTION_CREATE_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE)
                            .setType("application/gpx+xml")
                            .putExtra(Intent.EXTRA_TITLE, "WristNova.gpx"),
                        EXPORT);
                  }
                } catch (IOException | ActivityNotFoundException e) {
                  toast("Không thể xuất GPX");
                }
              });
        });
  }

  @Override
  protected void onActivityResult(int code, int result, Intent data) {
    super.onActivityResult(code, result, data);
    if (code != EXPORT
        || result != RESULT_OK
        || data == null
        || data.getData() == null
        || pendingGpx == null) return;
    String xml = pendingGpx;
    pendingGpx = null;
    worker.execute(
        () -> {
          try (OutputStream out = getContentResolver().openOutputStream(data.getData(), "wt")) {
            if (out == null) throw new IOException();
            out.write(xml.getBytes(StandardCharsets.UTF_8));
            main.post(() -> toast("Đã lưu GPX"));
          } catch (Exception e) {
            main.post(() -> toast("Không ghi được GPX"));
          }
        });
  }

  private void toast(String s) {
    Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
  }

  private int dp(int value) {
    return Math.round(getResources().getDisplayMetrics().density * value);
  }
}
