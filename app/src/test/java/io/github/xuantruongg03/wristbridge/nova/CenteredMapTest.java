package io.github.xuantruongg03.wristbridge.nova;

import static org.junit.Assert.*;

import java.util.Map;
import org.junit.Test;

public class CenteredMapTest {
  private final Route.Point origin = new Route.Point(10, 106);

  @Test
  public void compensatedCenterAndScaleSurviveZoomAndHeadingChanges() {
    for (int bearing = 0; bearing < 360; bearing++) {
      WatchPlan plan = new WatchPlan(5);
      plan.centered = true;
      assertTrue(plan.fix(origin, 0, 5, 0, bearing));
      for (int scale : new int[] {0, -2, 2, 1, -1}) {
        plan.setLevel(scale);
        WatchPlan.Frame image = plan.take(0, false).lookAhead();
        assertEquals(240, image.watchX(origin));
        assertEquals(240, image.watchY(origin));
        assertEquals(bearing, image.heading, 0);
        assertEquals(512 * Math.pow(2, 15 + scale * .5) * 480, image.world * 640, .01);
      }
    }
  }

  @Test
  public void keepLastImageCoordinatesWhenNegotiationFinishesMidstream() {
    WatchPlan p = new WatchPlan(3);
    p.fix(origin, 0, 5, 0, 300);
    WatchPlan.Frame first = p.take(0, false);
    p.delivered(first);
    p.centered = true;
    p.fix(origin, 3000, 5, 3000, 300);
    assertEquals(216, p.visibleFrame().lookAhead().watchY(origin));
    WatchPlan.Frame second = p.take(3000, false);
    assertEquals(240, second.lookAhead().watchY(origin));
    assertEquals(216, p.visibleFrame().lookAhead().watchY(origin));
    p.delivered(second);
    assertEquals(240, p.visibleFrame().lookAhead().watchY(origin));
  }

  @Test
  public void requestNextFrameBeforeTheVisiblePhotoRunsOut() {
    WatchPlan plan = new WatchPlan(10);
    plan.saving = plan.centered = true;
    plan.fix(origin, 0, 12, 0, 0, 51);
    WatchPlan.Frame frame = plan.take(0, false);
    plan.delivered(frame);
    Route.Point moving = new Route.Point(10 + 30.0 / 111195, 106);
    plan.fix(moving, 2500, 12, 2500, 0, 21);
    int drift = 240 - frame.watchY(moving);
    assertTrue(drift < 36 && drift > 20);
    assertNull(plan.take(2500, true));
    assertNotNull(plan.take(2500, false));
    plan.failed(2550);
    assertNull(plan.take(5000, false));
  }

  @Test
  public void oldMapRetainsHazardsThatWillRotateIntoView() throws Exception {
    Route r = new Route();
    r.points.add(origin);
    r.points.add(new Route.Point(10.01, 106));
    r.length = origin.distance(r.points.get(1));
    r.along.add(0d);
    r.along.add(r.length);
    r.roads.local(r, Map.of(r.pointAt(150).display(), 1));
    WatchPlan.Frame south = new WatchPlan.Frame(origin, 0, 7, 180);
    assertEquals(0, r.roads.markers(r, south, 0, false).length());
    assertEquals(1, r.roads.markers(r, south, 0, true).length());
    WatchPlan.Frame[] photos = WatchPlan.sheets(r, true);
    for (int i = 0; i <= 100; i++) {
      WatchPlan.Frame frame = photos[Math.min(photos.length - 1, i * photos.length / 100)];
      Route.Point fix = r.pointAt(r.length * i / 100);
      assertTrue(Math.hypot(frame.watchX(fix) - 240, frame.watchY(fix) - 240) < 45);
    }
  }
}
