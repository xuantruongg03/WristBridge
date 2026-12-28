package io.github.xuantruongg03.wristbridge.nova;

import static org.junit.Assert.*;

import java.io.*;
import java.util.*;
import java.util.zip.*;
import org.json.*;
import org.junit.Test;

public class Navigation18Test {
  @Test
  public void shareDestinationAndAllowlistedRedirects() throws Exception {
    MapsShare.Place p =
        MapsShare.resolve(
            "Điểm đến https://maps.app.goo.gl/abc123?g_st=i",
            u -> "https://www.google.com/maps/place/Ho+Guom/@20,104,2z/data=!3d21.03!4d105.8");
    assertEquals("Ho Guom", p.name);
    assertEquals("21.03,105.8", p.point);
    assertEquals(
        "10.3,106.7", MapsShare.resolve("https://maps.google.com/?q=10.300%2C106.7").point);
    assertEquals(
        "12,107",
        MapsShare.resolve("https://google.com/maps/dir/?api=1&origin=10,100&destination=12%2C107")
            .point);
    assertEquals("B", MapsShare.resolve("https://www.google.com.vn/maps/dir/A/B/@10,106,8z").name);
    assertNull(MapsShare.resolve("https://google.com/maps/place/Cho+Ben+Thanh/@20,100,17z").point);
  }

  @Test
  public void noUntrustedFetchNoCameraPosition() {
    for (String url :
        List.of(
            "https://example.com/maps?q=21,105",
            "https://google.com.evil.test/maps?q=10,11",
            "https://google.com/maps/@1,2,3z",
            "https://goo.gl/maps/abc@evil",
            "https://google.com@evil.test/maps/place/A")) {
      assertThrows(
          IOException.class,
          () ->
              MapsShare.resolve(
                  url,
                  u -> {
                    fail();
                    return null;
                  }));
    }
    assertThrows(
        IOException.class,
        () -> MapsShare.resolve("https://maps.app.goo.gl/abc", u -> "http://localhost/"));
    int[] count = {0};
    assertThrows(
        IOException.class,
        () ->
            MapsShare.resolve(
                "https://maps.app.goo.gl/abc",
                u -> {
                  count[0]++;
                  return u.toString();
                }));
    assertEquals(3, count[0]);
  }

  @Test
  public void googleCardIsStandalone() throws Exception {
    MapsNotice n = MapsNotice.parse("100 m", "Rẽ trái vào Hai Bà Trưng", "8 phút");
    assertEquals("left", n.direction);
    assertTrue(n.near);
    JSONObject m = new JSONObject(n.encode(123, true));
    assertEquals("maps", m.getString("source"));
    assertEquals(1, m.getInt("pulse"));
    assertFalse(m.has("pin") || m.has("cue"));
    assertEquals(0, new JSONObject(n.encode(124, false)).getInt("pulse"));
    assertEquals("slight-right", MapsNotice.parse("0,3 km", "Chếch phải", "").direction);
    assertFalse(MapsNotice.parse("1.5 mi", "Turn right", "").near);
    assertEquals("roundabout", MapsNotice.parse("Turn left at roundabout", "50 m", "").direction);
    assertNull(MapsNotice.parse("Xem lại địa điểm", "Bình luận mới", ""));
    assertNull(MapsNotice.parse("50 km/h", "Tốc độ", ""));
  }

  private static Route north(double degrees) {
    Route r = new Route();
    for (int i = 0; i <= 10; i++) {
      r.points.add(new Route.Point(21 + degrees * i / 10, 105));
      r.along.add(r.points.get(0).distance(r.points.get(i)));
    }
    r.length = r.along.get(10);
    r.cues.add(new Route.Cue(r.length / 2, "Rẽ phải", "right"));
    r.cues.add(new Route.Cue(r.length, "Đến đích", "finish"));
    return r;
  }

  @Test
  public void watchZoomAndAllSheetBoundaries() {
    WatchPlan plan = new WatchPlan(3);
    Route r = north(.05);
    assertTrue(plan.fix(r.points.get(0), 1000, 10, 1000, 0, 250));
    plan.delivered(plan.take(1000, false));
    assertTrue(plan.fix(r.points.get(0), 4000, 10, 4000, 0, 50));
    assertTrue(plan.take(4000, false).zoom > plan.visibleFrame().zoom);
    assertEquals(1, WatchPlan.sheets(north(.001)).length);
    WatchPlan.Frame[] frames = WatchPlan.sheets(r);
    assertEquals(6, frames.length);
    for (int i = 0; i <= 1000; i++) {
      Route.Point p = r.pointAt(r.length * i / 1000);
      WatchPlan.Frame f = frames[Math.min(5, i * 6 / 1000)];
      assertTrue(Math.hypot(f.watchX(p) - 240, f.watchY(p) - 240) < 140);
    }
  }

  @Test
  public void vietRouteAndProfile() throws Exception {
    String response =
        """
{"code":"OK","paths":[{"time":155000,"points":{"coordinates":[[105,21],[105,21.001],[105.003,21.001]]},
"instructions":[{"sign":0,"interval":[0,1]},{"sign":2,"street_name":"Phố Huế","interval":[1,2]},{"sign":4,"interval":[2,2]}]}]}
""";
    Route r = Route.viet(response);
    assertEquals(3, r.minutes);
    assertEquals("right", r.cues.get(0).direction);
    assertEquals(111.2, r.cues.get(0).offset, .1);
    assertEquals("finish", r.cues.get(1).direction);
    assertThrows(JSONException.class, () -> Route.viet(response.replace("[1,2]", "[3,4]")));
    String url = Services.vietEndpoint(r.points.get(0), r.points.get(2), "motorcycle", "a&b");
    assertTrue(
        url.contains(
            "apikey=a%26b&point=21.000000,105.000000&point=21.001000,105.003000&points_encoded=false&vehicle=motorcycle"));
    assertThrows(
        IllegalArgumentException.class,
        () -> Services.vietEndpoint(r.points.get(0), r.points.get(2), "bike", "test"));
  }

  private byte[] roads() throws Exception {
    ByteArrayOutputStream b = new ByteArrayOutputStream();
    try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(b))) {
      out.writeBytes("WB18");
      out.writeByte(0);
      out.writeInt(2100000);
      out.writeInt(10500000);
      out.writeInt(2101000);
      out.writeInt(10500000);
      for (int val : new int[] {60, 50, 40, 30}) out.writeByte(val);
      for (int bearing : new int[] {180, 0}) {
        out.writeByte(1);
        out.writeInt(bearing == 180 ? 2100150 : 2100250);
        out.writeInt(10500000);
        out.writeShort(bearing);
      }
    }
    return b.toByteArray();
  }

  @Test
  public void vehicleDirectionAndApproach() throws Exception {
    Route r = north(.01);
    byte[] data = roads();
    r.roads = RoadAtlas.read(new ByteArrayInputStream(data), r, true);
    assertEquals(40, r.roads.limit(r, 200));
    assertEquals(60, RoadAtlas.read(new ByteArrayInputStream(data), r, false).limit(r, 200));
    assertEquals(1, r.roads.hazards().size());
    Route.Guide g = new Route.Guide(r);
    g.update(r.points.get(1));
    RoadAtlas.Session a = new RoadAtlas.Session();
    RoadAtlas.State s = a.update(g, 15, 6, 200);
    assertTrue(s.alarm && s.over && s.warn.contains("Camera"));
    assertEquals(54, s.kmh);
    WatchTurns.Prompt p = new WatchTurns(r, "motorcycle").update(g, "Rẽ phải", null, 6, 200);
    p.road = s;
    JSONObject packet = new JSONObject(p.encode(1, "abc"));
    assertEquals(40, packet.getInt("max"));
    assertTrue(packet.getBoolean("alarm"));
    assertFalse(a.update(g, 15, 6, 200).alarm);
    assertEquals("", a.update(g, 15, 6, 9000).display());
    assertEquals("", a.update(g, 15, 30, 200).display());
    assertFalse(a.update(g, 10, 6, 200).over);
    assertTrue(a.update(g, 15, 6, 200).alarm);
    g.update(new Route.Point(21.001, 105.01));
    assertEquals(0, a.update(g, 15, 5, 0).max);
    Collections.reverse(r.points);
    assertEquals(30, r.roads.limit(r, 200));
  }

  @Test
  public void personalRedLightAndZeppEncoding() {
    Route r = north(.01);
    r.roads.local(r, Map.of("21.002,105", 2, "21.002,105.05", 1, "bad", 1));
    assertEquals(1, r.roads.hazards().size());
    Route.Guide g = new Route.Guide(r);
    g.update(r.points.get(0));
    assertTrue(new RoadAtlas.Session().update(g, 5, 5, 0).warn.contains("đèn đỏ"));
    String code = ZeppTrack.guide(r);
    assertTrue(code.startsWith("WB2.") && code.contains("|2") && code.endsWith("|73uw"));
    for (int i = 0; i < 3000; i++) r.cues.add(new Route.Cue(i / 3.0, "Rẽ trái", "left"));
    assertTrue(ZeppTrack.guide(r).length() <= 2047);
  }

  @Test
  public void shippedVietnamIndexCanBeRead() throws Exception {
    Route r = new Route();
    r.points.add(new Route.Point(21.03486, 105.85345));
    r.points.add(new Route.Point(21.03382, 105.85339));
    r.along.add(0.0);
    r.length = r.points.get(0).distance(r.points.get(1));
    r.along.add(r.length);
    try (InputStream file = new FileInputStream("src/main/assets/roads.pack")) {
      RoadAtlas roads = RoadAtlas.read(file, r, true);
      assertEquals(50, roads.limit(r, 45));
    }
  }

  @Test
  public void richZeppPacketBudgetsUnicodeAndKeepsExitNumber() {
    Route r = north(.01);
    r.minutes = 13;
    r.cues.clear();
    r.cues.add(new Route.Cue(r.length / 2, "Vòng xuyến, lối ra 3 · Nguyễn Huệ", "roundabout"));
    r.cues.add(new Route.Cue(r.length * .75, "Chếch trái · A|B:C!D", "slight-left"));
    String code = ZeppTrack.detailed(r);
    assertTrue(code, code.startsWith("WB3.") && code.contains("!13|93uw.3:Nguyễn Huệ|l"));
    assertTrue(code, code.endsWith(":A B C D"));
    for (int i = 0; i < 300; i++)
      r.cues.add(new Route.Cue(i, "Rẽ trái · Nguyễn Thị Minh Khai nối dài", "left"));
    String full = ZeppTrack.detailed(r);
    assertTrue(full.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 2047);
    assertTrue(full.contains("|93uw.3"));
  }

  @Test
  public void importDirectionsInOrderAndIgnoreMapCamera() throws Exception {
    MapsShare.Place trip =
        MapsShare.resolve(
            "https://maps.app.goo.gl/abc123",
            url ->
                "https://www.google.com/maps/dir/?api=1&origin=10%2C106&destination=11%2C106&waypoints=10.3%2C106%7C10.7%2C106&travelmode=two-wheeler");
    assertEquals("motorcycle", trip.profile);
    assertEquals(List.of("10,106", "10.3,106", "10.7,106", "11,106"), trip.stops);
    assertEquals(
        List.of("", "Hồ Gươm", "21,105"),
        MapsShare.resolve(
                "https://www.google.com/maps/dir//H%E1%BB%93+G%C6%B0%C6%A1m/21,105/@40,108,8z/data=!3d33!4d114")
            .stops);
    assertEquals(
        List.of("", "21,105"), MapsShare.resolve("https://maps.google.com/?daddr=21,105").stops);
    assertTrue(MapsShare.resolve("https://google.com/maps/place/Ho+Guom").stops.isEmpty());
    assertThrows(
        IOException.class, () -> MapsShare.resolve("https://google.com/maps/dir/A/B/C/D/E/F"));
    assertThrows(
        IOException.class, () -> MapsShare.resolve("https://google.com/maps/dir/99,105/21,105"));
    assertThrows(
        IOException.class,
        () -> MapsShare.resolve("https://google.com/maps/dir/A/https%3A%2F%2Fexample.org/B"));
  }

  @Test
  public void routingKeepsStopsAndReroutesOnlyTheRemainingLegs() throws Exception {
    Route.Point start = new Route.Point(21, 105), end = new Route.Point(21.001, 105.002);
    List<Route.Point> stops = List.of(new Route.Point(21.001, 105));
    String url = Services.endpoint(start, end, "car", false, stops);
    assertTrue(url.contains("/105.000000,21.000000;105.000000,21.001000;105.002000,21.001000?"));
    assertFalse(url.contains("alternatives"));
    String moto = Services.endpoint(start, end, "motorcycle", false, stops);
    JSONObject request =
        new JSONObject(java.net.URLDecoder.decode(moto.split("json=")[1], "UTF-8"));
    assertEquals(3, request.getJSONArray("locations").length());
    assertEquals(
        21.001, request.getJSONArray("locations").getJSONObject(1).getDouble("lat"), .000001);
    String body =
        """
{"code":"Ok","routes":[{"duration":120,"legs":[
  {"steps":[{"maneuver":{"type":"depart"},"geometry":{"coordinates":[[105,21],[105,21.001]]}}]},
  {"steps":[{"maneuver":{"type":"depart"},"geometry":{"coordinates":[[105,21.001],[105.002,21.001]]}}]}
]}]}
""";
    Route route = Route.parse(body, false, stops);
    assertEquals(3, route.points.size());
    assertEquals(1, route.stopOffsets.size());
    assertEquals("right", route.cues.get(0).direction);
    assertEquals(111, route.stopOffsets.get(0), 1);
    assertThrows(JSONException.class, () -> Route.parse(body));
    for (double progress : new double[] {20, 140}) {
      Route.Guide guide = new Route.Guide(route);
      guide.update(route.pointAt(progress));
      Rerouter reroute = new Rerouter(end, "car");
      Route.Point lost = new Route.Point(21.003, 105.0002);
      guide.update(lost);
      reroute.observe(guide, lost, 0, 4, 0);
      reroute.observe(guide, lost, 2000, 4, 2000);
      Rerouter.Request retry = reroute.observe(guide, lost, 4000, 4, 4000);
      assertEquals(progress < 110 ? stops : List.of(), retry.stops);
    }
  }
}
