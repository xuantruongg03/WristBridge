package io.github.xuantruongg03.wristbridge.nova;

import static org.junit.Assert.*;

import java.util.*;
import org.json.*;
import org.junit.Test;

public class JunctionDetailTest {
  private static Route road(double turnAt) {
    Route r = new Route();
    r.points.add(new Route.Point(10.77, 106.69));
    r.points.add(new Route.Point(10.77 + turnAt / 111195, 106.69));
    r.points.add(new Route.Point(10.77 + turnAt / 111195, 106.74));
    r.along.add(0d);
    for (int i = 1; i < r.points.size(); i++) {
      r.length += r.points.get(i - 1).distance(r.points.get(i));
      r.along.add(r.length);
    }
    return r;
  }

  private static WatchPlan plan() {
    WatchPlan p = new WatchPlan(5);
    p.saving = p.adaptive = p.centered = true;
    return p;
  }

  private static void fix(WatchPlan p, Route r, double at, double speed, long time) {
    assertTrue(p.fix(r.pointAt(at), time, speed, time, r.courseAt(at), 1000, r, at));
  }

  @Test
  public void bendWithoutInstructionAndVisibleExit() {
    for (int left : new int[] {30, 45, 55, 70, 100, 120, 140}) {
      Route r = road(left);
      WatchPlan p = plan();
      assertEquals(left, WatchPlan.detailDistance(r, 0, 1000), 5.01);
      fix(p, r, 0, 6, 0);
      WatchPlan.Frame live = p.current(0);
      double gap = (240 - live.watchY(r.points.get(1))) * 640.0 / 360;
      assertTrue("junction visible " + left + " gap " + gap, gap > 80 && gap < 181);
      assertTrue(live.watchX(r.pointAt(left + 18)) > 248);
      assertEquals(10, WatchPlan.detailDistance(r, 0, 10), 0);
    }
  }

  @Test
  public void pinStaysAtGpsAsTheImageLooksAroundABend() {
    Route r = road(12);
    WatchPlan p = plan();
    fix(p, r, 0, 8, 0);
    WatchPlan.Frame image = p.take(0, false);
    assertTrue(image.center.lon > r.points.get(0).lon);
    assertTrue(image.center.distance(r.pointAt(0)) > 12);
    assertTrue(p.coversLatest(image, 0));
    assertEquals(0, p.current(0).center.distance(r.pointAt(0)), .01);
    fix(p, r, 24, 8, 3000);
    assertTrue(p.coversLatest(image, 3000));
    assertEquals(90, p.current(3000).heading, .01);
    assertEquals(0, p.current(3000).center.distance(r.pointAt(24)), .01);
    assertFalse(p.coversLatest(image, 16000));
  }

  @Test
  public void slowRadioNeverCancelsManualLevelsOrLosesCoverage() {
    Route r = road(1900);
    for (double speed : new double[] {0, 5.8, 12, 20, 45})
      for (int latency : new int[] {1000, 3000, 7000, 14000, 25000}) {
        WatchPlan p = plan();
        p.observeDelivery(latency);
        fix(p, r, 0, speed, 0);
        double last = 0;
        for (int level = -2; level <= 2; level++) {
          assertTrue(p.setLevel(level));
          WatchPlan.Frame f = p.take(0, false);
          assertTrue(f.zoom > last);
          assertTrue(WatchPlan.covered(f, r.pointAt(0)));
          assertTrue(WatchPlan.covered(f, r.pointAt(speed * (latency + 2000) / 1000)));
          assertEquals(level, f.level);
          last = f.zoom;
        }
      }
  }

  @Test
  public void longTripsUsePreloadedOverviewOnlyUntilLiveImageIsReady() {
    WatchPlan p = plan();
    Route r = road(2000);
    fix(p, r, 0, 6, 0);
    WatchPlan.Frame overview = WatchPlan.sheets(r, true)[0];
    assertTrue(WatchPlan.needsDetail(overview, p.current(0)));
    assertSame(overview, overview.lookAhead());
    p.firstDelivered(overview);
    assertSame(overview, p.visibleFrame());
    assertNotNull(p.take(0, false));
    p.setLevel(2);
    p.requestRefresh();
    assertEquals(2, p.take(1, false).level);
    p.reset();
    assertNull(p.current(1));
  }

  @Test
  public void wrongWayOrOffRouteCannotBorrowTheForwardRoad() {
    Route r = road(40);
    WatchPlan p = plan();
    p.fix(r.pointAt(0), 0, 8, 0, 180, Double.POSITIVE_INFINITY, null, -1);
    assertEquals(0, p.take(0, false).center.distance(r.pointAt(0)), .01);
  }

  @Test
  public void streetPaletteIsVectorOnlyAndHasLegibleSideRoads() throws Exception {
    assertTrue(StreetStyle.dark(0, 5));
    assertFalse(StreetStyle.dark(0, 6));
    assertFalse(StreetStyle.dark(0, 17));
    assertTrue(StreetStyle.dark(0, 18));
    assertTrue(StreetStyle.dark(2, 12));
    assertFalse(StreetStyle.dark(1, 22));
    for (boolean night : new boolean[] {false, true})
      for (boolean full : new boolean[] {true, false}) {
        String style = StreetStyle.json(night, full);
        assertFalse(style.contains("@"));
        assertFalse(style.contains("raster"));
        JSONObject spec = new JSONObject(style);
        assertEquals(
            "vector", spec.getJSONObject("sources").getJSONObject("osm").getString("type"));
        JSONArray layers = spec.getJSONArray("layers");
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < layers.length(); i++)
          assertTrue(ids.add(layers.getJSONObject(i).getString("id")));
        assertTrue(
            ids.containsAll(Arrays.asList("names", "side-roads", "main-roads", "road-edge")));
        assertEquals(full, ids.contains("buildings"));
      }
  }
}
