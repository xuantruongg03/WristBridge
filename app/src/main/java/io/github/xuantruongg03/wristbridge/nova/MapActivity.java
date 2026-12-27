package io.github.xuantruongg03.wristbridge.nova;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.location.*;
import android.net.Uri;
import android.os.*;
import android.text.InputFilter;
import android.text.TextUtils;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import androidx.core.content.FileProvider;
import io.github.xuantruongg03.wristbridge.R;
import io.github.xuantruongg03.wristbridge.nova.Route.Point;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.Consumer;
import org.maplibre.android.MapLibre;
import org.maplibre.android.annotations.*;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.*;
import org.maplibre.android.maps.*;

@SuppressWarnings("deprecation")
public final class MapActivity extends Activity implements LocationListener {
  private static final int NIGHT = 0xff09161f,
      PANEL = 0xff15313c,
      MINT = 0xff75f2ce,
      INK = 0xffecf6fb;
  private static final int FROM_GPS = 18, START = 19, EXPORT = 20;

  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private final Handler main = new Handler(Looper.getMainLooper());
  private int generation, captureId;
  private boolean rendered, visible, ready, waitingGps, takingPicture;
  private boolean redrawRoute;
  private Point origin, destination;
  private Route route;
  private String target = "", profile = "car", pendingGpx;
  private LocationManager location;
  private MapView view;
  private MapLibreMap map;
  private Marker current;
  private NavigationService nav;
  private TextView title, detail, device;
  private EditText field;
  private Button action;
  private final ServiceConnection connection =
      new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName c, IBinder binder) {
          nav = ((NavigationService.Local) binder).get();
          nav.callback = MapActivity.this::progress;
          nav.link.listener = device::setText;
          device.setText(nav.link.status);
          if (active()) {
            syncTrip();
            draw(true);
          }
          refresh();
        }

        @Override
        public void onServiceDisconnected(ComponentName c) {
          nav = null;
          refresh();
        }
      };

  @Override
  public void onCreate(Bundle state) {
    super.onCreate(state);
    MapLibre.getInstance(getApplicationContext());
    location = getSystemService(LocationManager.class);
    LinearLayout page = column();
    page.setFitsSystemWindows(true);
    page.setBackgroundColor(NIGHT);
    LinearLayout top = row();
    top.setPadding(dp(14), dp(5), dp(10), dp(4));
    ImageView logo = new ImageView(this);
    logo.setImageResource(R.drawable.nova);
    top.addView(logo, dp(34), dp(34));
    TextView brand = text("Bản đồ", 19, MINT);
    brand.setTypeface(Typeface.DEFAULT_BOLD);
    brand.setPadding(dp(9), 0, 0, 0);
    top.addView(brand, weight(1));
    top.addView(button("Đã lưu", false, v -> places(null)));
    top.addView(button("Đồng hồ", false, v -> wear()));
    page.addView(top);
    LinearLayout search = row();
    search.setPadding(dp(12), dp(3), dp(12), dp(10));
    field = new EditText(this);
    field.setTextSize(16);
    field.setHint("Địa điểm hoặc tọa độ");
    field.setHintTextColor(0xffabc4cd);
    field.setSingleLine();
    field.setFilters(new InputFilter[] {new InputFilter.LengthFilter(500)});
    field.setBackground(bg(PANEL));
    field.setPadding(dp(12), dp(10), dp(8), dp(10));
    field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
    field.setOnEditorActionListener(
        (v, id, e) -> {
          search();
          return true;
        });
    search.addView(field, new LinearLayout.LayoutParams(0, dp(48), 1));
    search.addView(button("Tìm", true, v -> search()));
    search.addView(button("GPS", false, v -> locate()));
    page.addView(search);
    view = new MapView(this);
    page.addView(view, new LinearLayout.LayoutParams(-1, 0, 1));
    TextView credit =
        text("© OpenStreetMap contributors · OpenFreeMap · OSRM · Valhalla", 11, 0xffb4c8ce);
    credit.setGravity(Gravity.CENTER);
    credit.setOnClickListener(v -> info());
    page.addView(credit, -1, dp(23));
    LinearLayout bottom = column();
    bottom.setPadding(dp(16), dp(4), dp(16), dp(10));
    title = text("", 19, INK);
    title.setTypeface(Typeface.DEFAULT_BOLD);
    title.setMaxLines(2);
    title.setEllipsize(TextUtils.TruncateAt.END);
    detail = text("", 14, 0xffbfd4dc);
    detail.setMaxLines(2);
    device = text("Đồng hồ · Chọn thiết bị", 13, MINT);
    device.setSingleLine();
    device.setEllipsize(TextUtils.TruncateAt.END);
    device.setOnClickListener(v -> wear());
    bottom.addView(title);
    bottom.addView(detail);
    bottom.addView(device, -1, dp(29));
    LinearLayout controls = row();
    action = button("Tìm tuyến", true, v -> primary());
    controls.addView(action, weight(1.35f));
    controls.addView(button("Tuyến", false, v -> options()), weight(1));
    controls.addView(button("Gửi S5", false, v -> snapshot()), weight(1));
    bottom.addView(controls);
    page.addView(bottom);
    setContentView(page);
    getWindow()
        .setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    if (state != null) {
      origin = parse(state.getString("from"));
      destination = parse(state.getString("to"));
      target = state.getString("label", "");
      profile = state.getString("profile", "car");
    } else readIntent(getIntent());
    refresh();
    view.onCreate(state);
    view.addOnDidFailLoadingMapListener(
        error -> {
          ready = false;
          detail.setText(R.string.load_error);
        });
    view.addOnDidFinishRenderingFrameListener(
        (full, frame, draw) -> {
          if (full) rendered = true;
        });
    view.getMapAsync(
        m -> {
          map = m;
          map.addOnCameraMoveStartedListener(reason -> rendered = false);
          if (state == null)
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(21.0285, 105.8542), 12));
          map.addOnMapLongClickListener(
              p -> {
                choose(new Point(p.getLatitude(), p.getLongitude()), "");
                return true;
              });
          load();
        });
    bindService(new Intent(this, NavigationService.class), connection, BIND_AUTO_CREATE);
  }

  private void load() {
    if (map == null) return;
    ready = false;
    rendered = false;
    map.setStyle(
        WatchRenderer.STYLE,
        s -> {
          ready = true;
          draw(true);
          refresh();
        });
  }

  private void readIntent(Intent intent) {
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
    if (origin != null) b.putString("from", origin.display());
    if (destination != null) b.putString("to", destination.display());
    b.putString("label", target);
    b.putString("profile", profile);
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
    if (redrawRoute) draw(false);
  }

  @Override
  protected void onPause() {
    visible = false;
    view.onPause();
    super.onPause();
  }

  @Override
  protected void onStop() {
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
    generation++;
    worker.shutdownNow();
    main.removeCallbacksAndMessages(null);
    if (nav != null) {
      nav.callback = null;
      nav.link.listener = null;
    }
    unbindService(connection);
    view.onDestroy();
    super.onDestroy();
  }

  private static Point parse(String input) {
    String point = Coordinates.parse(input);
    if (point == null) return null;
    String[] parts = point.split(",");
    return new Point(Double.parseDouble(parts[0]), Double.parseDouble(parts[1]));
  }

  private boolean active() {
    return nav != null && nav.active();
  }

  private boolean canChange() {
    if (active()) {
      toast("Dừng chỉ đường trước khi đổi tuyến");
      return false;
    }
    return true;
  }

  private void changed() {
    generation++;
    route = null;
    if (title != null) {
      draw(true);
      refresh();
    }
  }

  private void refresh() {
    if (active()) {
      action.setText(R.string.stop_action);
      title.setText(nav.guidance);
      detail.setText(
          getString(
              R.string.remaining,
              Route.distance(route.length - Math.max(0, nav.guide.progress)),
              target));
      return;
    }
    action.setText(
        route != null
            ? "Bắt đầu"
            : destination != null && origin == null ? "Lấy GPS" : "Tìm tuyến");
    title.setText(route != null ? route.summary() : destination == null ? "Đi đâu tiếp?" : target);
    detail.setText(
        route != null
            ? mode() + " · " + target
            : origin == null
                ? "Nhấn giữ bản đồ để chọn điểm hoặc tìm theo tên."
                : "Từ " + origin.display() + " · " + mode());
  }

  private String mode() {
    return switch (profile) {
      case "motorcycle" -> "Xe máy";
      case "bike" -> "Xe đạp";
      case "foot" -> "Đi bộ";
      default -> "Ô tô";
    };
  }

  private LatLng latLng(Point p) {
    return new LatLng(p.lat, p.lon);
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
      map.addPolyline(new PolylineOptions().addAll(line).color(0xff1261e0).width(5));
      if (fit)
        map.moveCamera(
            CameraUpdateFactory.newLatLngBounds(
                new LatLngBounds.Builder().includes(line).build(), dp(32)));
    }
    if (origin != null)
      map.addMarker(new MarkerOptions().position(latLng(origin)).title("Điểm đi"));
    if (destination != null)
      map.addMarker(new MarkerOptions().position(latLng(destination)).title(target));
    if (route == null && fit) {
      Point focus = destination != null ? destination : origin;
      if (focus != null) map.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng(focus), 15));
    }
  }

  private void choose(Point p, String name) {
    if (!canChange()) return;
    String label = name.isEmpty() ? p.display() : name;
    new AlertDialog.Builder(this)
        .setTitle(label)
        .setItems(
            new String[] {"Đặt làm điểm đến", "Đặt làm điểm đi", "Lưu địa điểm"},
            (d, i) -> {
              if (i == 2) {
                places(p);
                return;
              }
              if (i == 0) {
                destination = p;
                target = label;
              } else {
                cancelGps();
                origin = p;
              }
              changed();
            })
        .show();
  }

  private void places(Point p) {
    Intent intent = new Intent(this, MainActivity.class);
    if (p != null) intent.putExtra("prefill", p.display());
    startActivity(intent);
  }

  private <T> void request(String loading, Callable<T> job, Consumer<T> done) {
    int token = ++generation;
    detail.setText(loading);
    worker.execute(
        () -> {
          try {
            T result = job.call();
            main.post(
                () -> {
                  if (token != generation || isFinishing()) return;
                  refresh();
                  done.accept(result);
                });
          } catch (Exception e) {
            main.post(
                () -> {
                  if (token == generation) {
                    if (e instanceof Route.Motorway) detail.setText(R.string.motorway);
                    else detail.setText(R.string.busy);
                  }
                });
          }
        });
  }

  private void search() {
    if (!canChange()) return;
    cancelGps();
    String q = field.getText().toString().trim();
    if (q.isEmpty()) {
      field.requestFocus();
      toast("Nhập tên địa điểm");
      return;
    }
    getSystemService(InputMethodManager.class).hideSoftInputFromWindow(field.getWindowToken(), 0);
    field.clearFocus();
    Point p = parse(q);
    if (p != null) {
      choose(p, "");
      return;
    }
    if (q.contains("://") || q.matches("[-+., 0-9]+")) {
      toast(getString(R.string.invalid));
      return;
    }
    request(
        "Tìm với Photon…",
        () -> Services.search(q),
        results -> {
          if (results.isEmpty()) {
            toast("Không tìm thấy địa điểm");
            return;
          }
          String[] names = new String[results.size()];
          for (int i = 0; i < names.length; i++) names[i] = results.get(i).name;
          new AlertDialog.Builder(this)
              .setTitle("Kết quả tìm kiếm")
              .setItems(names, (d, i) -> choose(results.get(i).point, names[i]))
              .show();
        });
  }

  private void primary() {
    if (active()) {
      nav.end();
      return;
    }
    cancelGps();
    if (destination == null) {
      toast("Chọn điểm đến bằng cách tìm kiếm hoặc nhấn giữ bản đồ");
      return;
    }
    if (origin == null) {
      locate();
      return;
    }
    if (route == null) {
      if (origin.distance(destination) < 20) {
        toast("Hai điểm quá gần nhau");
        return;
      }
      String[] modes = {"Xe máy", "Ô tô", "Xe đạp", "Đi bộ"};
      new AlertDialog.Builder(this)
          .setTitle("Chọn phương tiện")
          .setItems(
              modes,
              (d, i) -> {
                profile = new String[] {"motorcycle", "car", "bike", "foot"}[i];
                Point a = origin, b = destination;
                String mode = profile;
                request(
                    "Đang tính tuyến…",
                    () -> Services.route(a, b, mode),
                    r -> {
                      route = r;
                      draw(true);
                      refresh();
                    });
              })
          .show();
    } else {
      boolean motorcycle = profile.equals("motorcycle");
      String provider = motorcycle ? "Valhalla" : "OSRM";
      new AlertDialog.Builder(this)
          .setTitle(mode() + " · " + route.summary())
          .setMessage(
              "Khi lệch đường, WristBridge tự gửi vị trí GPS và điểm đến cho "
                  + provider
                  + " để tính lại tuyến, kể cả khi khóa màn hình. Cần có mạng."
                  + (motorcycle
                      ? "\n\n"
                          + "Ưu tiên tránh cao tốc. Dữ liệu có thể thiếu đường cấm xe máy. Luôn"
                          + " theo biển báo."
                      : ""))
          .setPositiveButton(
              "Bắt đầu",
              (d, i) -> {
                if (access(START)) begin();
              })
          .setNegativeButton("Hủy", null)
          .show();
    }
  }

  private void begin() {
    if (nav == null || route == null) return;
    cancelGps();
    try {
      generation++;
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
    if (code == 31) {
      if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) testAlert();
      return;
    }
    if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
        != PackageManager.PERMISSION_GRANTED) {
      toast("Để lập tuyến thủ công, nhấn giữ bản đồ chọn điểm đi.");
      return;
    }
    if (code == START) begin();
    else if (code == FROM_GPS) locate();
  }

  @SuppressLint("MissingPermission")
  private void locate() {
    if (active()) {
      if (ready && current != null)
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(current.getPosition(), 16));
      return;
    }
    if (!access(FROM_GPS)) return;
    if (!location.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
      toast("Bật dịch vụ vị trí trước.");
      return;
    }
    cancelGps();
    waitingGps = true;
    detail.setText(R.string.gps_pending);
    location.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this);
    if (location.isProviderEnabled(LocationManager.NETWORK_PROVIDER))
      location.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 1000, 0, this);
    main.postDelayed(noGps, 30000);
  }

  private final Runnable noGps =
      () -> {
        cancelGps();
        detail.setText(R.string.gps_missing);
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
    if (!active() && "Đã đến đích".equals(nav.guidance)) title.setText(nav.guidance);
    if (!visible || fix == null || !ready) return;
    if (current == null)
      current = map.addMarker(new MarkerOptions().position(latLng(fix)).title("Bạn"));
    else current.setPosition(latLng(fix));
    map.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng(fix), 16));
  }

  private void chooseInterval() {
    if (nav == null || !nav.link.connected()) {
      toast("Kết nối S5 trước");
      return;
    }
    int[] choices = {5, 3, 10, 0};
    new AlertDialog.Builder(this)
        .setTitle("Bản đồ GPS khi khóa màn hình")
        .setMessage(
            "S5 nhận vị trí khoảng 2 giây một lần. Bản đồ tự xoay theo hướng di"
                + " chuyển, giữ hướng khi dừng. Tốc độ cập nhật tùy XMS. Chế độ nhanh tốn pin hơn.")
        .setPositiveButton(
            "Chọn tốc độ",
            (d, unused) -> {
              if (nav == null) return;
              int session = nav.link.session();
              new AlertDialog.Builder(this)
                  .setTitle("Thời gian tối thiểu giữa hai ảnh")
                  .setItems(
                      new String[] {
                        "5 giây · Khuyên dùng",
                        "3 giây · Nhanh",
                        "10 giây · Tiết kiệm pin",
                        "Tắt gửi tự động"
                      },
                      (dlg, i) -> {
                        if (nav == null || !nav.link.connected() || session != nav.link.session())
                          return;
                        nav.setWatchInterval(choices[i]);
                        toast(
                            choices[i] == 0
                                ? "Đã tắt bản đồ GPS nền"
                                : "Đã bật GPS nền cho S5 · " + choices[i] + " giây");
                      })
                  .show();
            })
        .setNegativeButton("Hủy", null)
        .show();
  }

  private void wear() {
    if (nav == null) {
      toast("Đang khởi tạo");
      return;
    }
    XiaomiLink link = nav.link;
    new AlertDialog.Builder(this)
        .setTitle("Đồng hồ")
        .setItems(
            new String[] {
              link.connected() ? "Ngắt Xiaomi XMS" : "Kết nối Watch S5 qua Mi Fitness",
              "Gửi ảnh bản đồ hiện tại lên S5",
              "Bản đồ GPS khi khóa màn hình · "
                  + (nav.maps.seconds() == 0 ? "Tắt" : nav.maps.seconds() + " giây"),
              "Amazfit · Chia sẻ tuyến cho Zepp",
              "Lưu tệp GPX",
              "Thiết lập nhận chỉ dẫn rẽ",
              "Thử thông báo đồng hồ",
              "Thử rung và mũi tên S5",
              "Mở bản đồ trên S5"
            },
            (d, i) -> {
              switch (i) {
                case 0 -> {
                  if (link.connected()) {
                    nav.setWatchInterval(0);
                    link.close();
                  } else link.connect(this);
                }
                case 1 -> snapshot();
                case 2 -> chooseInterval();
                case 3 -> export(true);
                case 4 -> export(false);
                case 5 ->
                    new AlertDialog.Builder(this)
                        .setTitle("Nhận chỉ dẫn")
                        .setMessage(
                            "S5 · Cài hoặc cập nhật WristKit ở tab Đồng hồ. Mở biểu tượng bản đồ"
                                + " trong WristKit. Kết nối S5 qua Mi Fitness và chọn gửi ảnh. Bật"
                                + " bản đồ GPS nền trong mục Đồng hồ để tự cập nhật khi chỉ đường."
                                + " S5 hiển thị khoảng cách đến chỗ rẽ và đến đích. Xe máy và ô tô"
                                + " rung 1 nhịp ở 200 m, 2 nhịp ở 50 m. Bật rung trong cài đặt đồng"
                                + " hồ.\n\n"
                                + "Amazfit · Trong Zepp, mở thiết bị → Thông báo ứng dụng và chọn"
                                + " WristBridge. Dùng Chia sẻ tuyến hoặc nhập GPX vào Zepp nếu mẫu"
                                + " hỗ trợ.\n\n"
                                + "Cả hai · Cho phép thông báo trên Android. Nhấn Bắt đầu để nhận"
                                + " chỉ dẫn rẽ. Điện thoại tự tính lại nếu đi lệch tuyến và có"
                                + " mạng.")
                        .setPositiveButton("Đóng", null)
                        .show();
                case 6 -> testAlert();
                case 7 -> testTurn();
                case 8 -> link.openMap();
              }
            })
        .show();
  }

  private void testTurn() {
    if (active()) {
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
            new String[] {"Rẽ trái · 150 m · 1 nhịp", "Rẽ phải · 40 m · 2 nhịp"},
            (d, i) -> {
              if (nav != null && !active() && nav.link.connected()) {
                nav.link.turn(WatchTurns.demo(i == 0), true);
                toast("Kiểm tra mũi tên và rung trên S5");
              }
            })
        .setNegativeButton("Hủy", null)
        .show();
  }

  @SuppressLint("MissingPermission")
  private void testAlert() {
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
            .setContentTitle("WristBridge · Thử kết nối")
            .setSmallIcon(R.drawable.turn)
            .setContentText("Ví dụ · 150 m nữa rẽ phải")
            .setTimeoutAfter(18000)
            .build());
    if (!active() && nav != null && nav.link.connected()) nav.link.turn("Thử · 150 m nữa rẽ phải");
    toast("Hãy kiểm tra đồng hồ");
  }

  private void snapshot() {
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
            device.setText(R.string.capture_timeout);
          }
        },
        8000);
    device.setText(R.string.capturing);
    map.snapshot(
        bitmap -> {
          if (capture != captureId) return;
          takingPicture = false;
          if (isDestroyed() || !channel.connected() || epoch != channel.session()) return;
          if (bitmap == null) {
            toast("Không lấy được ảnh bản đồ");
            return;
          }
          float scale = Math.min(404f / bitmap.getWidth(), 350f / bitmap.getHeight());
          Bitmap copy =
              Bitmap.createScaledBitmap(
                  bitmap,
                  Math.max(1, Math.round(bitmap.getWidth() * scale)),
                  Math.max(1, Math.round(bitmap.getHeight() * scale)),
                  true);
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

  private void options() {
    new AlertDialog.Builder(this)
        .setTitle("Tuyến đường")
        .setItems(
            new String[] {
              "Xem toàn tuyến",
              "Các bước chỉ đường",
              "Đảo chiều",
              "Chọn lại phương tiện",
              "Lưu điểm đến",
              "Xóa tuyến và hai điểm",
              "Tải lại bản đồ",
              "Nguồn dữ liệu và quyền riêng tư"
            },
            (d, i) -> {
              if (i == 7) {
                info();
                return;
              }
              if (i == 6) {
                load();
                return;
              }
              if (i == 0) {
                draw(true);
                return;
              }
              if (i == 1) {
                if (route == null) {
                  toast("Tìm tuyến trước");
                  return;
                }
                String[] lines = new String[route.cues.size()];
                for (int j = 0; j < lines.length; j++) {
                  Route.Cue cue = route.cues.get(j);
                  lines[j] = Route.distance(cue.offset) + " · " + cue.instruction;
                }
                new AlertDialog.Builder(this)
                    .setTitle("Tính từ điểm đi")
                    .setItems(lines, null)
                    .setPositiveButton("Đóng", null)
                    .show();
                return;
              }
              if (!canChange()) return;
              if (i == 2) {
                if (origin == null || destination == null) {
                  toast("Cần hai điểm");
                  return;
                }
                Point swap = origin;
                origin = destination;
                destination = swap;
                target = swap.display();
                changed();
              } else if (i == 3) {
                changed();
                primary();
              } else if (i == 4) places(destination);
              else {
                cancelGps();
                destination = origin = null;
                target = "";
                field.setText("");
                changed();
              }
            })
        .show();
  }

  private void info() {
    new AlertDialog.Builder(this)
        .setTitle("Bản đồ WristNova · WristBridge")
        .setMessage(
            "MapLibre · OpenFreeMap · © OpenMapTiles · © OpenStreetMap contributors (ODbL). Tải bản"
                + " đồ trực tuyến theo vùng bạn xem. Từ khóa tìm kiếm được gửi đến Photon. Hai điểm"
                + " được gửi đến Valhalla cho xe máy hoặc OSRM cho phương tiện khác.\n\n"
                + "Khi lệch tuyến, vị trí GPS và điểm đến được gửi lại để tìm đường, cả khi khóa"
                + " màn hình. XMS chỉ gửi cho đồng hồ bạn chọn. Ảnh đã gửi được lưu trên đồng hồ."
                + " GPX chứa toàn bộ tọa độ tuyến.\n\n"
                + "Hãy tuân theo biển báo và dừng xe trước khi thao tác.")
        .setPositiveButton("Đóng", null)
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

  private void export(boolean share) {
    if (route == null) {
      toast("Tìm tuyến trước khi xuất");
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

  private LinearLayout column() {
    LinearLayout v = row();
    v.setOrientation(LinearLayout.VERTICAL);
    return v;
  }

  private LinearLayout row() {
    LinearLayout v = new LinearLayout(this);
    v.setGravity(Gravity.CENTER_VERTICAL);
    return v;
  }

  private LinearLayout.LayoutParams weight(float w) {
    return new LinearLayout.LayoutParams(0, -2, w);
  }

  private GradientDrawable bg(int color) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(color);
    g.setCornerRadius(dp(15));
    return g;
  }

  private Button button(String label, boolean primary, View.OnClickListener click) {
    Button b = new Button(this);
    b.setText(label);
    b.setAllCaps(false);
    b.setMinWidth(0);
    b.setMinimumWidth(0);
    b.setMinHeight(dp(48));
    b.setPadding(dp(12), dp(6), dp(12), dp(6));
    b.setBackground(
        new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x336bffe4),
            bg(primary ? MINT : NIGHT),
            null));
    b.setTextColor(primary ? NIGHT : MINT);
    b.setTextSize(15);
    b.setOnClickListener(click);
    return b;
  }

  private TextView text(String s, int size, int color) {
    TextView t = new TextView(this);
    t.setText(s);
    t.setTextSize(size);
    t.setTextColor(color);
    return t;
  }
}
