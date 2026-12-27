package io.github.xuantruongg03.wristbridge.nova;

import static org.junit.Assert.*;

import org.json.*;
import org.junit.Test;

public class SimulationTest {
  private Route path() {
    Route r = new Route();
    for (Route.Point p :
        new Route.Point[] {
          new Route.Point(10, 106),
          new Route.Point(10.002, 106),
          new Route.Point(10.002, 106.003),
          new Route.Point(10, 106)
        }) {
      if (!r.points.isEmpty()) r.length += r.points.get(r.points.size() - 1).distance(p);
      r.points.add(p);
      r.along.add(r.length);
    }
    r.minutes = 2;
    r.cues.add(new Route.Cue(r.along.get(1), "Rẽ phải · Lê Duẩn", "right"));
    r.cues.add(new Route.Cue(r.along.get(2), "Rẽ phải · Bến Thành", "right"));
    r.cues.add(new Route.Cue(r.length, "Đến đích", "finish"));
    return r;
  }

  @Test
  public void speedIsIndependentOfPlaybackRateAndGps() {
    Route r = path();
    RouteSimulation s = new RouteSimulation(r, "motorcycle", 0);
    assertEquals(0, s.course(), .01);
    s.tick(1000);
    assertEquals(s.speed, s.cursor.progress, .01);
    s.speedUp(1000);
    s.tick(2000);
    assertEquals(2, s.rate);
    assertEquals(3 * s.speed, s.cursor.progress, .01);
    assertEquals(Math.round(3.6 * s.speed), s.prompt().road.kmh);
    s.toggle(2000);
    s.tick(45000);
    assertTrue(s.paused);
    assertEquals(3 * s.speed, s.cursor.progress, .01);
    s.toggle(45000);
    s.tick(46000);
    assertEquals(5 * s.speed, s.cursor.progress, .01);
  }

  @Test
  public void upcomingTurnPlayheadAndSimulatedPacketsAreIsolated() throws Exception {
    Route r = path();
    Route.Guide actual = new Route.Guide(r);
    actual.update(r.points.get(0));
    double before = actual.progress;
    RouteSimulation s = new RouteSimulation(r, "car", 800);
    s.approach(900);
    assertEquals(45, s.left(), .01);
    WatchTurns.Prompt turn = s.prompt();
    JSONObject sent = new JSONObject(turn.encode(1, null));
    assertTrue(sent.getBoolean("sim"));
    assertEquals(0, sent.getInt("pulse"));
    assertFalse(sent.optBoolean("alarm"));
    assertEquals("right", sent.getString("dir"));
    s.approach(1100);
    assertEquals(1, s.cursor.next);
    assertEquals(90, s.course(), .1);
    assertEquals(before, actual.progress, 0);
    s.seek(r.length + 50, 10000);
    assertTrue(s.paused && s.cursor.arrived);
    assertEquals(0, s.location().distance(r.points.get(0)), .01);
    s.toggle(11000);
    assertEquals(0, s.cursor.progress, 0);
    assertFalse(s.paused);
    s.seek(Double.NaN, 12500);
    assertEquals(0, s.cursor.progress, 0);
  }

  @Test
  public void skipAtTheLastCueFinishesAndCanReplay() {
    Route r = path();
    RouteSimulation s = new RouteSimulation(r, "motorcycle", 0);
    s.seek(r.length - 75, 1);
    s.approach(2);
    assertEquals(45, s.left(), .01);
    s.approach(3);
    assertTrue(s.paused && s.cursor.arrived);
    s.tick(50000);
    assertEquals(r.length, s.cursor.progress, 0);
    s.toggle(52000);
    assertFalse(s.paused || s.cursor.arrived);
    assertEquals(0, s.cursor.progress, 0);
  }

  @Test
  public void satelliteIsAnAttributedWmtsWithStreetOverlay() throws Exception {
    JSONObject style = new JSONObject(SatelliteStyle.JSON);
    assertEquals(8, style.getInt("version"));
    JSONObject source = style.getJSONObject("sources").getJSONObject("earth");
    String tile = source.getJSONArray("tiles").getString(0);
    assertTrue(tile.startsWith("https://tiles.maps.eox.at/"));
    assertTrue(tile.contains("/{z}/{y}/{x}.jpg"));
    assertTrue(source.getString("attribution").contains("CC BY-NC-SA"));
    assertEquals(
        "transportation_name",
        style.getJSONArray("layers").getJSONObject(5).getString("source-layer"));
  }
}
