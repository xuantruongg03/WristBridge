package io.github.xuantruongg03.wristbridge.nova;

import static org.junit.Assert.*;

import java.util.Map;
import org.json.*;
import org.junit.Test;

public class RoundMapTest {
  @Test
  public void arrowClearsBottomPanelAtAllAngles() {
    Route.Point here = new Route.Point(21, 105);
    for (int heading = 0; heading < 360; heading++) {
      WatchPlan.Frame f = new WatchPlan.Frame(here, 100, 10, heading);
      WatchPlan.Frame v = f.lookAhead();
      assertEquals(f.zoom, v.zoom, 0);
      assertEquals(f.heading, v.heading, 0);
      assertEquals(240, v.watchX(here));
      assertEquals(216, v.watchY(here));
    }
  }

  private Route route() {
    Route r = new Route();
    r.points.add(new Route.Point(21, 105));
    r.points.add(new Route.Point(21.02, 105));
    r.length = r.points.get(0).distance(r.points.get(1));
    r.along.add(0d);
    r.along.add(r.length);
    r.minutes = 10;
    r.cues.add(new Route.Cue(200, "Rẽ trái · Phố Huế", "left"));
    r.cues.add(new Route.Cue(340, "Rẽ phải", "right"));
    r.cues.add(new Route.Cue(r.length, "Đến đích", "finish"));
    return r;
  }

  @Test
  public void markersFollowTheShownFrameAndExpireAfterPassing() throws Exception {
    Route r = route();
    r.roads.local(
        r,
        Map.of(
            r.pointAt(130).display(),
            1,
            r.pointAt(240).display(),
            3,
            r.pointAt(1200).display(),
            4));
    WatchPlan.Frame f = new WatchPlan.Frame(r.points.get(0), 100, 18, 0).lookAhead();
    JSONArray pins = r.roads.markers(r, f, 20);
    assertEquals(2, pins.length());
    JSONArray first = pins.getJSONArray(0);
    assertEquals(240, first.getInt(0));
    assertEquals(1, first.getInt(2));
    assertEquals(110, first.getInt(3));
    assertTrue(first.getInt(1) > pins.getJSONArray(1).getInt(1));
    assertEquals(1, r.roads.markers(r, f, 150).length());
    assertEquals(0, r.roads.markers(r, f, -1).length());
    assertEquals(0, r.roads.markers(r, f, 245).length());
    assertEquals(
        0,
        r.roads
            .markers(r, new WatchPlan.Frame(r.points.get(0), 200, 18, 180).lookAhead(), 0)
            .length());
  }

  @Test
  public void sendDurationEstimateAndImmediateSecondTurnOnly() throws Exception {
    Route r = route();
    Route.Guide g = new Route.Guide(r);
    WatchTurns t = new WatchTurns(r, "motorcycle");
    String text = g.update(r.pointAt(70));
    JSONObject cue = new JSONObject(t.update(g, text, null, 5, 50).encode(10, null));
    assertEquals("right", cue.getString("after"));
    assertEquals(130, cue.getInt("meters"));
    assertEquals(10, cue.getInt("mins"));
    text = g.update(r.pointAt(210));
    assertFalse(new JSONObject(t.update(g, text, null, 5, 50).encode(11, null)).has("after"));
    assertFalse(new JSONObject(t.update(g, text, null, 5, 8500).encode(12, null)).has("mins"));
  }

  @Test
  public void rightAngleDoesNotRotateEarlyAndTheArrowFollowsTheActualSegment() {
    Route r = route();
    r.points.add(new Route.Point(21.02, 105.02));
    double corner = r.length;
    r.length += r.points.get(1).distance(r.points.get(2));
    r.along.add(r.length);
    for (double offset : new double[] {-50, -4, -.1, 0, 2, 20, 75}) {
      double at = corner + offset;
      Route.Point exact = r.pointAt(at);
      RouteSimulation sim = new RouteSimulation(r, "car", 0);
      sim.seek(at, 1);
      assertEquals(offset < 0 ? 0 : 90, sim.course(), .001);
      WatchPlan.Frame image = new WatchPlan.Frame(sim.location(), 1, 6, sim.course()).lookAhead();
      Route.Point ahead = r.pointAt(at + Math.min(5, offset < 0 ? -offset : 5));
      assertEquals(180, image.x(exact), .001);
      assertEquals(180, image.x(ahead), .001);
      assertTrue(image.y(ahead) < image.y(exact));
      int screenY = (image.watchY(exact) - 60) * 4 / 3;
      assertTrue(screenY + 24 < 248);
    }
    Route.Point jitter = new Route.Point(21.01, 105.00005);
    WatchPlan.Position p = WatchPlan.position(r, jitter, corner / 2, 358, true);
    assertEquals(105, p.point.lon, 1e-8);
    assertEquals(0, p.course, 1e-6);
    assertSame(jitter, WatchPlan.position(r, jitter, corner / 2, 175, true).point);
    assertSame(jitter, WatchPlan.position(r, jitter, corner / 2, 2, false).point);
    assertSame(jitter, WatchPlan.position(r, jitter, corner / 2 + 50, 2, true).point);
  }
}
