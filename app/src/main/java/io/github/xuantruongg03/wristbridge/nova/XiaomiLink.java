package io.github.xuantruongg03.wristbridge.nova;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import com.xiaomi.xms.wearable.Wearable;
import com.xiaomi.xms.wearable.auth.Permission;
import com.xiaomi.xms.wearable.message.MessageApi;
import com.xiaomi.xms.wearable.node.Node;
import com.xiaomi.xms.wearable.tasks.Task;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Consumer;
import org.json.JSONException;
import org.json.JSONObject;

/** Single selected XMS node. Transport success alone is never a receipt. */
final class XiaomiLink {
  private final io.github.xuantruongg03.wristbridge.BridgeApp app;
  private final Handler handler = new Handler(Looper.getMainLooper());
  private final MessageApi api;
  private String node, frameId, turnId;
  private int epoch, index, attempts;
  private long sequence, stamp, frameStamp, lastProbe;
  private boolean modern;
  boolean centered, adaptive;
  private int mapRequest;
  private boolean confirming;

  // A successful launch call does not establish that the watch page can receive maps.
  // Try twice while it starts. Never block GPS or older clients on this optional check.
  private void probePage(int request, int delay) {
    handler.postDelayed(
        () -> {
          if (!ready || request != mapRequest || !confirming) return;
          lastProbe = android.os.SystemClock.elapsedRealtime();
          api.sendMessage(node, "{\"v\":1,\"probe\":20}".getBytes(StandardCharsets.UTF_8));
        },
        delay);
  }

  private void pageConfirmed() {
    modern = true;
    if (confirming) {
      confirming = false;
      state("Trang bản đồ WristKit đã phản hồi qua Mi Fitness");
    }
  }

  private long stamp() {
    return stamp =
        Math.max(Math.max(sequence, stamp) + 1, android.os.SystemClock.elapsedRealtime());
  }

  private boolean haptics() {
    return app.getSharedPreferences("planner", 0).getBoolean("turnHaptics", true);
  }

  boolean canDisplayGoogle() {
    if (ready && !modern && android.os.SystemClock.elapsedRealtime() - lastProbe > 4000) {
      lastProbe = android.os.SystemClock.elapsedRealtime();
      api.sendMessage(node, "{\"v\":1,\"probe\":20}".getBytes(StandardCharsets.UTF_8));
      state("Mở Bản đồ trong WristKit 0.20 trở lên để xem nền Google Maps");
    }
    return ready && modern;
  }

  private byte[] payload;
  private boolean ready;
  private final Runnable timeout = this::sendFrame;
  private final Runnable turnTimeout =
      () -> {
        turnId = null;
        state("Đồng hồ chưa xác nhận chỉ dẫn");
      };
  Consumer<String> listener;
  final WatchPower power = new WatchPower();
  Runnable disconnected, onReady, onVisible;
  Consumer<String> missingMap;
  java.util.function.IntConsumer setLevel, setNorth;
  private boolean launchAfterConnect;
  private Consumer<String> receipt;
  private boolean schematic, satellite;
  private final Runnable liveTimeout = () -> finishImage(false);

  String status = "Chưa kết nối đồng hồ";
  String photoTiming = "";

  XiaomiLink(Context c) {
    app = (io.github.xuantruongg03.wristbridge.BridgeApp) c.getApplicationContext();
    api = Wearable.getMessageApi(app);
  }

  void state(String text) {
    status = text;
    if (listener != null) listener.accept(text);
  }

  int session() {
    return epoch;
  }

  boolean connected() {
    return ready;
  }

  boolean busy() {
    return payload != null;
  }

  void close() {
    power.reset();
    confirming = false;
    mapRequest++;
    app.releaseXms(this);
    if (disconnected != null) disconnected.run();
    epoch++;
    handler.removeCallbacksAndMessages(null);
    payload = null;
    turnId = null;
    adaptive = centered = modern = false;
    lastProbe = 0;
    ready = false;
    if (node != null) api.removeListener(node);
    node = null;
    state("Đã ngắt XMS");
  }

  private <T> void waitFor(Task<T> task, int session, Consumer<T> accept) {
    task.addOnSuccessListener(
            handler::post,
            value -> {
              if (session == epoch) accept.accept(value);
            })
        .addOnFailureListener(
            handler::post,
            error -> {
              if (session == epoch) {
                close();
                state("XMS · Kiểm tra Mi Fitness, quyền và RPK");
              }
            });
  }

  void openMap() {
    if (!ready) {
      state("Kết nối XMS trước khi mở bản đồ");
      return;
    }
    int request = ++mapRequest;
    confirming = true;
    state("Đang kiểm tra trang bản đồ WristKit…");
    probePage(request, 1000);
    probePage(request, 3600);
    handler.postDelayed(
        () -> {
          if (ready && request == mapRequest && confirming) {
            confirming = false;
            state("Chưa nhận phản hồi. Mở Bản đồ trong WristKit rồi thử lại hoặc dùng thông báo.");
          }
        },
        8000);
    Wearable.getNodeApi(app)
        .launchWearApp(node, "/Nova")
        .addOnSuccessListener(
            handler::post,
            v -> {
              if (request == mapRequest && confirming) state("Đã yêu cầu mở bản đồ · Chờ WristKit");
            })
        .addOnFailureListener(
            handler::post,
            e -> {
              if (request == mapRequest && confirming)
                state("Mở biểu tượng bản đồ trong WristKit trên đồng hồ");
            });
  }

  void connect(Activity activity) {
    connect(activity, false);
  }

  void connect(Activity activity, boolean launch) {
    close();
    if (!app.reserveXms(this, this::close)) {
      state("Ngắt Bluetooth trực tiếp trong WristBridge và chờ Mi Fitness kết nối đồng hồ");
      return;
    }
    int session = epoch;
    launchAfterConnect = launch;
    state("Đang tìm qua Mi Fitness…");
    handler.postDelayed(
        () -> {
          if (session == epoch && !ready) {
            close();
            state("Hết thời gian kết nối đồng hồ");
          }
        },
        60000);
    waitFor(
        Wearable.getNodeApi(app).getConnectedNodes(),
        session,
        nodes -> {
          if (activity.isFinishing() || activity.isDestroyed()) return;
          if (nodes.isEmpty()) {
            close();
            state("Không tìm thấy đồng hồ trong Mi Fitness");
            return;
          }
          if (launch
              && nodes.size() == 1
              && nodes
                  .get(0)
                  .id
                  .equals(app.getSharedPreferences("planner", 0).getString("lastMapNode", ""))) {
            authorize(nodes.get(0), session, true);
            return;
          }
          String[] names = new String[nodes.size()];
          for (int i = 0; i < names.length; i++) names[i] = (i + 1) + ". " + nodes.get(i).name;
          new AlertDialog.Builder(activity)
              .setTitle("Chọn đồng hồ nhận bản đồ")
              .setItems(
                  names,
                  (dialog, i) -> {
                    if (session == epoch) authorize(nodes.get(i), session, true);
                  })
              .setOnCancelListener(d -> close())
              .show();
        });
  }

  private void authorize(Node selected, int session, boolean ask) {
    node = selected.id;
    state("Kiểm tra quyền XMS…");
    var auth = Wearable.getAuthApi(app);
    waitFor(
        auth.checkPermission(node, Permission.DEVICE_MANAGER),
        session,
        granted -> {
          if (!Boolean.TRUE.equals(granted)) {
            if (ask)
              waitFor(
                  auth.requestPermission(node, Permission.DEVICE_MANAGER),
                  session,
                  result -> authorize(selected, session, false));
            else {
              close();
              state("Chưa cấp quyền quản lý thiết bị");
            }
            return;
          }
          waitFor(
              Wearable.getNodeApi(app).isWearAppInstalled(node),
              session,
              installed -> {
                if (!Boolean.TRUE.equals(installed)) {
                  close();
                  state(
                      "Chưa có WristKit tương thích. Chỉ cài gói dành cho đúng mẫu đồng hồ. Có thể"
                          + " dùng thông báo.");
                  return;
                }
                waitFor(
                    api.addListener(
                        node,
                        (source, data) ->
                            handler.post(
                                () -> {
                                  if (session == epoch && ready && node.equals(source))
                                    receive(data);
                                })),
                    session,
                    ignored -> {
                      ready = true;
                      if (onReady != null) onReady.run();
                      app.getSharedPreferences("planner", 0)
                          .edit()
                          .putString("lastMapNode", node)
                          .apply();
                      state("XMS · " + selected.name);
                      if (launchAfterConnect) openMap();
                    });
              });
        });
  }

  private void receive(byte[] data) {
    if (data == null || data.length > 512) return;
    try {
      JSONObject m = new JSONObject(new String(data, StandardCharsets.UTF_8));
      if (m.optInt("v") != 1) return;
      if (m.has("mapVisible")) {
        if (power.visibility(m, android.os.SystemClock.elapsedRealtime())
            && m.optInt("mapVisible") == 1) {
          // A fast onShow arrives before the scheduled startup probes.
          // Visibility alone cannot tell us the supported map geometry.
          if (!centered) {
            lastProbe = android.os.SystemClock.elapsedRealtime();
            api.sendMessage(node, "{\"v\":1,\"probe\":20}".getBytes(StandardCharsets.UTF_8));
          }
          pageConfirmed();
          if (onVisible != null) onVisible.run();
        }
        return;
      }
      if (m.optInt("liveVersion") == 20) {
        centered = m.optInt("center") == 1;
        adaptive = centered && m.optInt("crop") == 1;
        pageConfirmed();
        return;
      }
      if (m.has("level") || m.has("north")) {
        if (m.length() != 2) return;
        if (m.opt("level") instanceof Integer level
            && Math.abs((long) level) <= 2
            && setLevel != null) setLevel.accept(level);
        if (m.opt("north") instanceof Integer direction
            && (direction == 0 || direction == 1)
            && setNorth != null) setNorth.accept(direction);
        return;
      }
      if (m.has("missing") && missingMap != null) {
        missingMap.accept(m.optString("missing"));
        return;
      }
      if (turnId != null && turnId.equals(m.optString("turnId"))) {
        handler.removeCallbacks(turnTimeout);
        turnId = null;
        if (!busy()) state("Đồng hồ đã nhận chỉ dẫn");
        return;
      }
      if (!busy() || !frameId.equals(m.optString("id")) || m.optInt("ack", -1) != index) return;
      handler.removeCallbacks(timeout);
      if (++index >= count()) {
        finishImage(true);
      } else {
        attempts = 0;
        sendFrame();
      }
    } catch (JSONException ignored) {
      /* Unrelated message. */
    }
  }

  void maps(MapsNotice card, boolean alert) {
    if (!ready) return;
    sequence = stamp();
    api.sendMessage(
        node, card.encode(sequence, alert && haptics()).getBytes(StandardCharsets.UTF_8));
  }

  void turn(String instruction) {
    turn(WatchTurns.plain(instruction), true);
  }

  // Small guidance packets are independent of the image queue and its ACKs.
  void turn(WatchTurns.Prompt prompt, boolean confirm) {
    if (!ready) return;
    boolean buzz = haptics();
    if (power.duplicate(prompt, confirm, buzz, android.os.SystemClock.elapsedRealtime())) return;
    sequence = stamp();
    String id = confirm || prompt.pulses > 0 ? UUID.randomUUID().toString().substring(0, 12) : null;
    byte[] data = prompt.encode(sequence, id, buzz).getBytes(StandardCharsets.UTF_8);
    if (id != null) {
      turnId = id;
      handler.removeCallbacks(turnTimeout);
      handler.postDelayed(turnTimeout, 9000);
      if (prompt.pulses > 0 || prompt.road != null && prompt.road.alarm) {
        long sent = sequence;
        // A single retry before the next GPS fix. Same sequence prevents a second buzz.
        handler.postDelayed(
            () -> {
              if (ready && sent == sequence && id.equals(turnId) && haptics())
                api.sendMessage(node, data);
            },
            900);
      }
    }
    api.sendMessage(node, data);
  }

  void position(String imageId, int x, int y, double heading) {
    position(imageId, x, y, heading, Double.NaN, new org.json.JSONArray());
  }

  void position(
      String imageId, int x, int y, double heading, double course, org.json.JSONArray marks) {
    position(imageId, x, y, heading, course, marks, null, 0, true, null);
  }

  void position(
      String imageId,
      int x,
      int y,
      double heading,
      double course,
      org.json.JSONArray marks,
      GoogleTiles.Credit credit,
      int level,
      boolean north,
      org.json.JSONArray trace) {
    if (!ready) return;
    if (trace != null || x < 60 || y < 60 || x > 420 || y > 420) x = y = -1;
    String data =
        "{\"v\":1,\"pin\":\""
            + imageId
            + "\",\"x\":"
            + x
            + ",\"y\":"
            + y
            + ",\"top\":"
            + Math.round(heading) % 360
            + ",\"rot\":"
            + (Double.isFinite(course) ? Math.round((course - heading + 360) / 22.5) % 16 : -1)
            + ",\"face\":"
            + (Double.isFinite(course) ? Math.floorMod(Math.round(course), 360L) : -1)
            + ",\"north\":"
            + (north ? 1 : 0)
            + ",\"level\":"
            + level
            + ",\"marks\":"
            + marks
            + (trace == null ? "" : ",\"trace\":" + trace)
            + ",\"stamp\":"
            + stamp()
            + (credit == null ? "" : credit.fields())
            + "}";
    api.sendMessage(node, data.getBytes(StandardCharsets.UTF_8));
  }

  void purge() {
    if (!ready) return;
    sequence = stamp();
    api.sendMessage(
        node, ("{\"v\":1,\"purge\":1,\"seq\":" + sequence + "}").getBytes(StandardCharsets.UTF_8));
  }

  void cancelLive() {
    if (receipt == null) return;
    handler.removeCallbacks(liveTimeout);
    handler.removeCallbacks(timeout);
    receipt = null;
    payload = null;
    state("Đã tạm dừng bản đồ GPS");
  }

  private int slot = -1;
  private boolean google;

  void sheet(int index, byte[] jpeg, boolean fallback, Consumer<String> done) {
    slot = index;
    try {
      liveImage(jpeg, fallback, false, done);
    } finally {
      slot = -1;
    }
  }

  void liveImage(byte[] jpeg, boolean fallback, boolean fromGoogle, Consumer<String> done) {
    if (!ready || busy() || jpeg.length == 0 || jpeg.length > 64 * 672) {
      done.accept(null);
      return;
    }
    google = fromGoogle;
    receipt = done;
    schematic = fallback;
    handler.postDelayed(liveTimeout, 18000);
    image(jpeg);
  }

  private void finishImage(boolean ok) {
    handler.removeCallbacks(liveTimeout);
    handler.removeCallbacks(timeout);
    Consumer<String> callback = receipt;
    receipt = null;
    payload = null;
    if (ok)
      state(
          callback == null
              ? "Đồng hồ xác nhận đã lưu ảnh bản đồ"
              : schematic ? "Đồng hồ · Đã gửi sơ đồ tuyến" : "Đồng hồ · Đã cập nhật bản đồ GPS");
    else state("Đồng hồ chưa xác nhận · Kiểm tra ứng dụng trên đồng hồ");
    if (callback != null) callback.accept(ok ? frameId : null);
  }

  void image(byte[] jpeg) {
    if (!ready || busy()) return;
    if (jpeg.length == 0 || jpeg.length > 64 * 672) {
      state("Ảnh quá lớn");
      return;
    }
    frameStamp = stamp();
    satellite =
        receipt != null
            && !google
            && !schematic
            && !app.getSharedPreferences("planner", 0).getBoolean("offline", false)
            && app.getSharedPreferences("planner", 0).getBoolean("satellite", true);
    frameId =
        slot < 0
            ? UUID.randomUUID().toString().substring(0, 16)
            : "r" + slot + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    index = attempts = 0;
    payload = jpeg;
    sendFrame();
  }

  private int count() {
    return (payload.length + 671) / 672;
  }

  private void sendFrame() {
    if (!ready || !busy()) return;
    if (++attempts > 3) {
      finishImage(false);
      return;
    }
    int start = index * 672;
    String piece =
        Base64.encodeToString(
            payload, start, Math.min(672, payload.length - start), Base64.NO_WRAP);
    String frame =
        "{\"v\":1,\"id\":\""
            + frameId
            + "\",\"i\":"
            + index
            + ",\"n\":"
            + count()
            + (receipt == null
                ? ""
                : ",\"live\":1,\"stamp\":" + frameStamp + (google ? ",\"gm\":1" : ""))
            + (satellite ? ",\"sat\":1" : "")
            + ",\"d\":\""
            + piece
            + "\"}";
    state("Gửi ảnh đồng hồ · " + (index + 1) + "/" + count());
    api.sendMessage(node, frame.getBytes(StandardCharsets.UTF_8));
    handler.postDelayed(timeout, 4500);
  }
}
