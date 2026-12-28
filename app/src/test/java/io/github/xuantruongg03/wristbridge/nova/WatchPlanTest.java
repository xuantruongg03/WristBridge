package io.github.xuantruongg03.wristbridge.nova;

import static org.junit.Assert.*;

import org.junit.Test;

public class WatchPlanTest {
  private static final Route.Point START = new Route.Point(21, 105);

  private static Route.Point east(double m) {
    return new Route.Point(21, 105 + m / (111195 * Math.cos(Math.toRadians(21))));
  }

  private WatchPlan plan(int period) {
    WatchPlan plan = new WatchPlan(period);
    assertTrue(plan.fix(START, 0, 0, 0));
    plan.delivered(plan.take(0, false));
    return plan;
  }

  @Test
  public void firstFixDoesNotWaitForScreenOrTimer() {
    WatchPlan p = new WatchPlan(5);
    assertNull(p.take(0, false));
    p.fix(START, 0, 0, 0);
    assertSame(START, p.take(0, false).center);
  }

  @Test
  public void noPhotoQueueOnSlowLink() {
    WatchPlan p = plan(3);
    for (int t = 2000; t <= 18000; t += 2000) {
      p.fix(east(t / 100), t, 10, t);
      assertNull(p.take(t, true));
    }
    WatchPlan.Frame afterAck = p.take(18001, false);
    assertEquals(18000, afterAck.time);
    assertEquals(180, START.distance(afterAck.center), 0.001);
    assertNull(p.take(18002, false));
  }

  @Test
  public void pinsContinueWhenMapIsThrottled() {
    WatchPlan p = plan(5);
    WatchPlan.Frame frame = p.visibleFrame();
    for (int t = 2000; t < 5000; t += 2000) {
      p.fix(east(t / 100), t, 10, t);
      assertNull(p.take(t, false));
      assertEquals(t, p.current(t).time);
      assertTrue(frame.watchX(p.current(t).center) > 240);
    }
    assertEquals(4000, p.take(5000, false).time);
  }

  @Test
  public void settingsAndStationaryNoise() {
    for (int s : new int[] {3, 5, 10}) {
      WatchPlan p = plan(s);
      p.fix(east(14), 2000, 5, 2000);
      assertNull(p.take(s * 1000 - 1, false));
      p.delivered(p.take(s * 1000, false));
      p.fix(east(19), s * 2000, 1, s * 2000);
      assertNull(p.take(s * 2000, false));
    }
  }

  @Test
  public void rejectOldOutOfOrderAndFutureFixes() {
    WatchPlan p = plan(3);
    assertFalse(p.fix(START, 0, 1, 2000));
    assertFalse(p.fix(START, 2001, 1, 2000));
    assertFalse(p.fix(START, 5000, 1, 18000));
    assertNull(p.current(18000));
    assertNull(p.take(18000, false));
  }

  @Test
  public void stopAndReconnectRequireFreshGps() {
    WatchPlan p = plan(5);
    p.reset();
    assertNull(p.current(2100));
    assertNull(p.visibleFrame());
    assertNull(p.take(2100, false));
    p.fix(START, 2200, 0, 2200);
    assertNotNull(p.take(2200, false));
  }

  @Test
  public void failureDoesNotAdvanceViewport() {
    WatchPlan p = plan(3);
    p.fix(east(100), 4000, 10, 4000);
    assertNotNull(p.take(4000, false));
    p.failed(4100);
    assertSame(START, p.visibleFrame().center);
    assertNull(p.take(9000, false));
    assertNotNull(p.take(9100, false));
  }

  @Test
  public void matchWatchSquareAndNorthUpMercator() {
    WatchPlan.Frame frame = plan(3).visibleFrame();
    assertEquals(240, frame.watchX(START));
    assertEquals(240, frame.watchY(START));
    assertEquals(340, frame.watchX(new Route.Point(21, 105 + 360.0 * 100 / (512 * 65536))));
    assertTrue(frame.watchY(new Route.Point(21.0001, 105)) < 240);
    assertTrue(frame.watchX(east(300)) > 420);
    assertTrue(new WatchPlan.Frame(START, 1000, 22).watchX(east(300)) < 420);
  }

  @Test
  public void antimeridianTakesShortPath() {
    WatchPlan.Frame frame = new WatchPlan.Frame(new Route.Point(0, 179.9999), 0, 1);
    assertTrue(frame.watchX(new Route.Point(0, -179.9999)) < 270);
  }

  @Test
  public void retryBasemapAfterTimeoutWhileStopped() {
    WatchPlan p = plan(5);
    p.delivered(p.visibleFrame(), true);
    p.fix(START, 8000, 0, 8000);
    assertNull(p.take(8000, false));
    p.fix(START, 21000, 0, 21000);
    assertNotNull(p.take(21000, false));
  }

  @Test(expected = IllegalArgumentException.class)
  public void rejectUnboundedSends() {
    new WatchPlan(0);
  }

  @Test
  public void manualZoomUsesSameFreshFixAndDiscardsStaleScale() {
    WatchPlan p = plan(10);
    WatchPlan.Frame initial = p.visibleFrame();
    assertFalse(p.setLevel(3));
    assertTrue(p.setLevel(2));
    assertNull(p.take(5, true));
    assertFalse(p.coversLatest(initial, 6));
    WatchPlan.Frame zoom = p.take(7, false);
    assertEquals(2, zoom.lookAhead().level);
    assertEquals(initial.world * 2, zoom.world, 0.001);
    assertEquals(initial.time, zoom.time);
    assertEquals(216, zoom.lookAhead().watchY(START));
    p.delivered(zoom);
    assertTrue(p.fix(START, 10, 15, 10, 90, 35));
    assertEquals(WatchPlan.zoom(15, 35) + 1, p.current(10).zoom, 0.001);
    assertFalse(p.setLevel(2));
    assertTrue(p.setLevel(-2));
    assertEquals(WatchPlan.zoom(15, 35) - 1, p.take(11, false).zoom, 0.001);
    assertTrue(p.setLevel(0));
    assertEquals(WatchPlan.zoom(15, 35), p.current(15).zoom, 0.001);
    assertTrue(p.setLevel(1));
    assertNull(p.take(15000, false));
    p.reset();
    p.fix(START, 20000, 15, 20000);
    assertEquals(0, p.take(20000, false).level);
  }

  @Test
  public void turnRefreshRespectsBusyLinkAndFailureBackoff() {
    WatchPlan p = plan(10);
    p.fix(START, 1000, 5, 1000, 359);
    assertNull(p.take(2000, false));
    p.fix(START, 2000, 5, 2000, 90);
    assertNull(p.take(2000, true));
    WatchPlan.Frame east = p.take(2000, false);
    assertEquals(90, east.heading, 0);
    assertTrue(east.lookAhead().watchY(east(20)) < east.lookAhead().watchY(START));
    p.delivered(east);
    p.fix(START, 3200, 5, 3200, 180);
    assertNull(p.take(3200, false));
    assertNotNull(p.take(4000, false));
    p.failed(4100);
    assertNull(p.take(6200, false));
    assertNotNull(p.take(14100, false));
  }

  @Test
  public void orientAndZoomWhileTransferIsPending() {
    WatchPlan p = new WatchPlan(10);
    p.fix(START, 1, 5, 1, 90);
    WatchPlan.Frame east = p.take(1, false);
    assertTrue(p.setNorth(true));
    assertFalse(p.coversLatest(east, 2));
    WatchPlan.Frame up = p.take(2, false);
    assertTrue(up.north);
    assertEquals(0, up.heading, 0);
    assertEquals(240, up.lookAhead().watchY(START));
    assertTrue(up.lookAhead().watchX(east(20)) > 240);
    p.delivered(up);
    p.fix(START, 4, 5, 4, 190);
    assertTrue(p.setLevel(1));
    WatchPlan.Frame zoom = p.take(5, false);
    assertTrue(zoom.north);
    assertTrue(p.setNorth(false));
    assertFalse(p.coversLatest(zoom, 6));
    assertTrue(p.visibleFrame().north);
    WatchPlan.Frame restored = p.take(6, false);
    assertFalse(restored.north);
    assertEquals(190, restored.heading, 0);
    assertEquals(1, restored.level);
    assertEquals(216, restored.lookAhead().watchY(START));
  }

  @Test
  public void leDuanRejectsDelayedCrossStreetImageAndBypassesTenSecondPeriod() {
    WatchPlan p = new WatchPlan(10);
    p.fix(START, 0, 6, 0, 42);
    WatchPlan.Frame old = p.take(0, false);
    p.fix(east(12), 2000, 6, 2000, 312);
    assertFalse(p.coversLatest(old, 2000));
    assertTrue(p.superseded(2000));
    assertNull(p.take(2000, true));
    WatchPlan.Frame turn = p.take(2000, false);
    assertEquals(312, turn.heading, 0);
    assertTrue(p.coversLatest(turn, 2000));
    assertFalse(p.superseded(2000));
    p.delivered(turn);
    p.fix(east(15), 4500, 6, 4500, 321);
    assertNotNull(p.take(4500, false));
    p.reset();
    p.fix(START, 5000, 5, 5000, 359);
    WatchPlan.Frame north = p.take(5000, false);
    p.fix(east(2), 6000, 6, 6000, 2);
    assertTrue(p.coversLatest(north, 6000));
  }
}
