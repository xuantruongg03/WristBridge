package io.github.xuantruongg03.wristbridge.nova;

import static org.junit.Assert.*;

import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

public class WatchTurnsTest {
  private static final String BODY =
      """
      {"code":"Ok","routes":[{"duration":170,"legs":[{"steps":[
      {"maneuver":{"type":"depart"},"geometry":{"coordinates":[[105,21],[105,21.003]]}},
      {"name":"Đường bên trái","maneuver":{"type":"turn","modifier":"right"},
      "geometry":{"coordinates":[[105,21.003],[105.002,21.003]]}},
      {"maneuver":{"type":"turn","modifier":"left"},
      "geometry":{"coordinates":[[105.002,21.003],[105.002,21.006]]}}
      ]}]}]}
      """;
  private Route route;
  private Route.Guide guide;
  private WatchTurns alerts;

  @Before
  public void start() throws Exception {
    route = Route.parse(BODY);
    guide = new Route.Guide(route);
    alerts = new WatchTurns(route, "motorcycle");
  }

  private WatchTurns.Prompt at(double remaining) {
    guide.progress = route.cues.get(guide.next).offset - remaining;
    return alerts.update(guide, "cue", null, 5, 100);
  }

  @Test
  public void warningOncePerThresholdDespiteGpsNoise() {
    assertEquals(0, at(205).pulses);
    assertEquals(1, at(200).pulses);
    assertEquals(0, at(201).pulses);
    assertEquals(0, at(189).pulses);
    assertEquals(2, at(50).pulses);
    assertEquals(0, at(53).pulses);
    assertEquals(0, at(48).pulses);
  }

  @Test
  public void closeFirstFixSkipsEarlyWarning() {
    assertEquals(2, at(30).pulses);
    assertEquals(0, at(75).pulses);
  }

  @Test
  public void distinctCuesAndRouteReplacement() {
    WatchTurns.Prompt a = at(40);
    assertEquals(2, a.pulses);
    guide.next++;
    WatchTurns.Prompt b = at(40);
    assertEquals(2, b.pulses);
    assertEquals("left", b.direction);
    assertNotEquals(a.id, b.id);
    guide.next--;
    assertEquals(0, at(40).pulses);
    alerts = new WatchTurns(route, "motorcycle");
    WatchTurns.Prompt replacement = at(40);
    assertNotEquals(a.id, replacement.id);
    assertEquals(2, replacement.pulses);
  }

  @Test
  public void quietOnStraightAndApproachToDestination() throws Exception {
    route = Route.parse(BODY.replace("right", "straight"));
    assertEquals("straight", route.cues.get(0).direction);
    guide = new Route.Guide(route);
    assertEquals(0, at(44).pulses);
    guide.next = route.cues.size() - 1;
    assertEquals("finish", at(38).direction);
    assertEquals(0, at(32).pulses);
    guide.arrived = true;
    assertNull(at(0).id);
  }

  @Test
  public void suppressWhileOffRouteRecalculatingOrUnreliable() {
    guide.progress = route.cues.get(0).offset - 150;
    assertNull(alerts.update(guide, "chờ", "chờ", 5, 0).id);
    guide.off = true;
    assertNull(alerts.update(guide, "off", null, 5, 0).id);
    guide.off = false;
    assertEquals(0, alerts.update(guide, "cue", null, 31, 0).pulses);
    assertEquals(0, alerts.update(guide, "cue", null, 10, 6000).pulses);
    assertNull(alerts.update(guide, "cue", null, 10, 10000).id);
    assertEquals(1, at(145).pulses);
  }

  @Test
  public void walkingCyclingAndCarThresholds() {
    for (String type : new String[] {"car", "bike", "foot"}) {
      alerts = new WatchTurns(route, type);
      int first = type.equals("car") ? 200 : type.equals("bike") ? 100 : 50;
      int second = type.equals("car") ? 50 : type.equals("bike") ? 30 : 15;
      assertEquals(0, at(first + 1).pulses);
      assertEquals(1, at(first).pulses);
      assertEquals(0, at(second + 1).pulses);
      assertEquals(2, at(second).pulses);
    }
  }

  @Test
  public void directionComesFromStructuredManeuver() throws Exception {
    for (String[] pair :
        new String[][] {
          {"slight left", "slight-left"},
          {"sharp left", "left"},
          {"slight right", "slight-right"},
          {"sharp right", "right"},
          {"uturn", "uturn"}
        }) {
      assertEquals(pair[1], Route.parse(BODY.replace("right", pair[0])).cues.get(0).direction);
    }
    assertEquals(
        "roundabout", Route.parse(BODY.replace("turn", "roundabout")).cues.get(0).direction);
  }

  @Test
  public void liveMetersToTurnAndDestinationAreIndependent() throws Exception {
    String text = guide.update(new Route.Point(21.002, 105));
    WatchTurns.Prompt p = alerts.update(guide, text, null, 5, 0);
    JSONObject m = new JSONObject(p.encode(80, "receipt"));
    assertEquals("right", m.getString("dir"));
    assertEquals("Rẽ phải · Đường bên trái", m.getString("label"));
    assertEquals(111, m.getInt("meters"));
    assertEquals(652, m.getInt("remaining"), 1);
    assertEquals("receipt", m.getString("turnId"));
    assertEquals(1, m.getInt("pulse"));
    assertEquals(text, m.getString("turn"));
    text = guide.update(new Route.Point(21.0022, 105));
    JSONObject next = new JSONObject(alerts.update(guide, text, null, 5, 0).encode(81, null));
    assertEquals(m.getString("cue"), next.getString("cue"));
    assertEquals(89, next.getInt("meters"));
    assertEquals(0, next.getInt("pulse"));
    assertFalse(next.has("turnId"));
  }

  @Test
  public void demosAndStatusAreSeparate() throws Exception {
    assertEquals(1, WatchTurns.demo(true).pulses);
    assertEquals(2, WatchTurns.demo(false).pulses);
    assertTrue(new JSONObject(WatchTurns.demo(true).encode(1, "a")).getBoolean("demo"));
    String text = "Đang chờ tín hiệu GPS";
    JSONObject plain = new JSONObject(WatchTurns.plain(text).encode(44, "b"));
    assertFalse(plain.has("cue"));
    assertFalse(plain.has("pulse"));
    assertEquals(text, plain.getString("turn"));
  }

  @Test
  public void roundWatchAlertStartsWithActualTurn() {
    at(150);
    assertEquals("↱ 150 m · Rẽ phải", WatchTurns.alertTitle(guide, null));
    assertTrue(WatchTurns.alertBody(guide, null, "").startsWith("Đường bên trái · Còn "));
    guide.off = true;
    assertEquals("WristBridge", WatchTurns.alertTitle(guide, null));
    assertEquals("Lệch tuyến", WatchTurns.alertBody(guide, null, "Lệch tuyến"));
  }

  @Test
  public void cheetahKeepsCornersAndBoundsTransfer() {
    assertEquals(
        "WB1.0.0.0.2s.2s.0",
        ZeppTrack.encode(
            java.util.List.of(
                new Route.Point(0, 0),
                new Route.Point(0, .0005),
                new Route.Point(0, .001),
                new Route.Point(.001, .001))));
    java.util.List<Route.Point> points = new java.util.ArrayList<>();
    for (int i = 0; i < 5000; i++)
      points.add(new Route.Point(21 + (i % 2) * 0.01, 105 + i * .0001));
    String encoded = ZeppTrack.encode(points);
    assertTrue(encoded.length() < 2048);
    assertTrue(encoded.split("[.]").length <= 225);
  }

  @Test
  public void onlyIdenticalSilentUpdatesCanBeSkipped() {
    WatchPower power = new WatchPower();
    WatchTurns.Prompt prompt = at(300);
    assertFalse(power.duplicate(prompt, false, true, 0));
    assertTrue(power.duplicate(prompt, false, true, 1000));
    assertFalse(power.duplicate(prompt, false, true, 6000));
    assertFalse(power.duplicate(at(290), false, true, 6300));
    assertFalse(power.duplicate(at(290), true, true, 6500));
    WatchTurns.Prompt alarm = at(40);
    assertTrue(alarm.pulses > 0);
    assertFalse(power.duplicate(alarm, false, true, 6600));
    assertFalse(power.duplicate(alarm, false, true, 6800));
    power.reset();
    assertFalse(power.duplicate(prompt, false, true, 7000));
    power.enabled = false;
    assertFalse(power.duplicate(prompt, false, true, 7100));
  }
}
