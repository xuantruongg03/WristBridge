package io.github.xuantruongg03.wristbridge.nova;

import static org.junit.Assert.*;

import org.junit.Test;

public class HeadingTest {
  private static final Route.Point ORIGIN = new Route.Point(21, 105);
  private static final Route.Point EAST = new Route.Point(21, 105.001);
  private static final Route.Point NORTH = new Route.Point(21.001, 105);

  @Test
  public void eastUpRotatesRouteAndWatchPin() {
    WatchPlan.Frame f = new WatchPlan.Frame(ORIGIN, 0, 9, 90);
    assertEquals(WatchPlan.SIZE / 2.0, f.x(EAST), 1e-6);
    assertTrue(f.y(EAST) < WatchPlan.SIZE / 2.0);
    assertTrue(f.watchY(EAST) < 240);
    assertEquals(240, f.watchX(EAST));
    assertTrue(f.watchX(NORTH) < 240);
    assertEquals(240, f.watchY(NORTH));
  }

  @Test
  public void diagonalAndSouthKeepCenterAndDistance() {
    WatchPlan.Frame north = new WatchPlan.Frame(ORIGIN, 0, 10, 0);
    double offset = north.x(EAST) - WatchPlan.SIZE / 2.0;
    for (int bearing = 0; bearing < 360; bearing += 15) {
      WatchPlan.Frame f = new WatchPlan.Frame(ORIGIN, 0, 10, bearing);
      assertEquals(240, f.watchX(ORIGIN));
      assertEquals(240, f.watchY(ORIGIN));
      assertEquals(
          offset,
          Math.hypot(f.x(EAST) - WatchPlan.SIZE / 2.0, f.y(EAST) - WatchPlan.SIZE / 2.0),
          1e-6);
    }
    WatchPlan.Frame south = new WatchPlan.Frame(ORIGIN, 0, 10, 180);
    assertTrue(south.watchY(NORTH) > 240);
  }

  @Test
  public void shortArcAndCleanTurns() {
    TravelHeading course = new TravelHeading();
    assertEquals(355, course.update(ORIGIN, 0, 5, 8, 355), 0);
    assertEquals(0.5, course.update(ORIGIN, 2000, 5, 8, 5), 0.001);
    assertEquals(90, course.update(EAST, 4000, 5, 8, 90), 0);
    assertEquals(270, course.update(ORIGIN, 6000, 5, 8, 270), 0);
  }

  @Test
  public void stationaryAndUnreliableFixesDoNotSpin() {
    TravelHeading course = new TravelHeading();
    course.update(ORIGIN, 0, 5, 8, 90);
    assertEquals(90, course.update(EAST, 2000, 5, 0.3, 12), 0);
    assertEquals(90, course.update(NORTH, 4000, 39, 7, 180), 0);
    assertEquals(0, course.update(NORTH, 18000, 5, 0, 180), 0);
  }

  @Test
  public void deriveFromMovementWhenBearingMissing() {
    TravelHeading course = new TravelHeading();
    double missing = Double.NaN;
    assertEquals(0, course.update(ORIGIN, 0, 5, missing, missing), 0);
    assertEquals(0, course.update(new Route.Point(21, 105.00002), 2000, 5, missing, missing), 0);
    assertEquals(90, course.update(EAST, 4000, 5, missing, missing), 0.01);
    course.reset();
    assertEquals(0, course.update(EAST, 6000, 5, 8, missing), 0);
  }

  @Test
  public void turningInPlaceUsesFastRefreshAndProjectsOnAcknowledgedImage() {
    WatchPlan p = new WatchPlan(3);
    p.fix(ORIGIN, 0, 8, 0, 359);
    p.delivered(p.take(0, false));
    p.fix(ORIGIN, 3000, 8, 3000, 2);
    assertNull(p.take(3000, false));
    p.fix(ORIGIN, 4000, 8, 4000, 90);
    WatchPlan.Frame next = p.take(4000, false);
    assertEquals(90, next.heading, 0);
    assertTrue(p.visibleFrame().watchX(EAST) > 240);
    p.delivered(next);
    assertEquals(240, p.visibleFrame().watchX(EAST));
    p.fix(ORIGIN, 5900, 8, 5900, 180);
    assertNull(p.take(5999, false));
    assertEquals(180, p.take(6000, false).heading, 0);
  }
}
