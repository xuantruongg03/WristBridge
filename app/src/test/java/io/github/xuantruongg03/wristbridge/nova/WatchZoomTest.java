package io.github.xuantruongg03.wristbridge.nova;

import static org.junit.Assert.*;

import java.nio.charset.StandardCharsets;
import org.junit.Test;

public class WatchZoomTest {
  private static Route sample() {
    Route r = new Route();
    r.points.add(new Route.Point(10.77, 106.69));
    r.points.add(new Route.Point(10.78, 106.69));
    r.length = r.points.get(0).distance(r.points.get(1));
    r.along.add(0d);
    r.along.add(r.length);
    return r;
  }

  private static WatchPlan.Frame frame(WatchPlan p, Route r, long t) {
    p.centered = p.adaptive = true;
    assertTrue(p.fix(r.points.get(0), t, 4, t, 0, 52, r, 0));
    WatchPlan.Frame first = p.take(t, false);
    assertNotNull(first);
    return first;
  }

  @Test
  public void eachSavedScaleStartsANewTripAndWatchButtonsStayTemporary() {
    Route r = sample();
    double previous = 0;
    for (int level = -2; level <= 2; level++) {
      WatchPlan p = new WatchPlan(5);
      p.setDefaultLevel(level);
      WatchPlan.Frame first = frame(p, r, 1);
      assertEquals(level, first.level);
      assertTrue(first.world > previous);
      previous = first.world;
      p.firstDelivered(first);
      assertTrue(p.setLevel(level == 0 ? 2 : 0));
      assertFalse(p.coversFirst(first, 2));
      p.reset();
      assertNull(p.visibleFrame());
      WatchPlan.Frame next = frame(p, r, 10);
      assertEquals(level, next.level);
      assertEquals(first.world, next.world, .01);
    }
  }

  @Test
  public void liveSaveRetiresStaleFrameAndAlsoPersistsUnchangedManualLevel() {
    Route r = sample();
    WatchPlan p = new WatchPlan(10);
    WatchPlan.Frame old = frame(p, r, 0);
    p.firstDelivered(old);
    WatchPlan.Frame pending = p.take(0, false);
    assertTrue(p.setDefaultLevel(1));
    assertFalse(p.coversLatest(pending, 1));
    assertFalse(p.coversFirst(old, 1));
    assertSame(old, p.visibleFrame());
    assertEquals(1, p.take(1, false).level);
    p.setLevel(-1);
    assertFalse(p.setDefaultLevel(-1));
    assertFalse(p.setDefaultLevel(3));
    p.reset();
    assertEquals(-1, frame(p, r, 2).level);
    p.setDefaultLevel(0);
    p.reset();
    assertEquals(0, frame(p, r, 3).level);
  }

  @Test
  public void evenSmallPreloadedRoutesMustHonorWiderSavedLevels() {
    Route r = sample();
    Route shortRoute = sample();
    shortRoute.points.set(1, r.pointAt(5));
    shortRoute.along.set(1, 5d);
    shortRoute.length = 5;
    WatchPlan.Frame overview = WatchPlan.sheets(shortRoute, true)[0];
    WatchPlan p = new WatchPlan(3);
    p.setDefaultLevel(-2);
    WatchPlan.Frame live = frame(p, shortRoute, 1);
    assertTrue(overview.zoom > live.zoom);
    assertTrue(WatchPlan.needsDetail(overview, live));
  }

  @Test
  public void zeppScaleIsBudgetedAndAutomaticKeepsWb3Compatibility() {
    Route r = sample();
    r.minutes = 13;
    r.cues.add(new Route.Cue(r.length / 2, "Rẽ trái · Pasteur", "left"));
    assertEquals(ZeppTrack.detailed(r), ZeppTrack.detailed(r, 0));
    assertTrue(ZeppTrack.detailed(r).startsWith("WB3."));
    for (int level : new int[] {-2, -1, 1, 2}) {
      String code = ZeppTrack.detailed(r, level);
      assertTrue(code.startsWith("WB4."));
      assertTrue(code.endsWith("!13!" + level + "|63uw:Pasteur"));
    }
    for (int i = 0; i < 300; i++)
      r.cues.add(new Route.Cue(i, "Rẽ phải · Nguyễn Thị Minh Khai", "right"));
    assertTrue(ZeppTrack.detailed(r, -2).getBytes(StandardCharsets.UTF_8).length <= 2047);
    assertThrows(IllegalArgumentException.class, () -> ZeppTrack.detailed(r, -3));
  }
}
