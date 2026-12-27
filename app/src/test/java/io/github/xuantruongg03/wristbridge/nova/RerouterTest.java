package io.github.xuantruongg03.wristbridge.nova;

import static org.junit.Assert.*;

import io.github.xuantruongg03.wristbridge.nova.Route.Point;
import org.junit.Before;
import org.junit.Test;

public class RerouterTest {
  private static final Point DEST = new Point(21.01, 105);
  private static final Point OFF = new Point(21.001, 105.001);
  private static final Point BACK = new Point(21.001, 105);
  private final Rerouter trip = new Rerouter(DEST, "motorcycle");
  private Route.Guide guide;
  private Route alternative;

  @Before
  public void routes() throws Exception {
    String route =
        """
        {"code":"Ok","routes":[{"duration":180,"legs":[{"steps":[
        {"maneuver":{"type":"depart"},"geometry":{"coordinates":[[105,21],[105,21.01]]}}
        ]}]}]}
        """;
    guide = new Route.Guide(Route.parse(route));
    alternative = Route.parse(route.replace("[105,21]", "[105.001,21.001]"));
  }

  private Rerouter.Request gps(Point point, long time, double accuracy) {
    guide.update(point);
    return trip.observe(guide, point, time, accuracy, time);
  }

  private Rerouter.Request deviate() {
    assertNull(gps(OFF, 0, 5));
    assertNull(gps(OFF, 2000, 5));
    Rerouter.Request r = gps(OFF, 4000, 5);
    assertNotNull(r);
    assertTrue(trip.owns(r));
    return r;
  }

  @Test
  public void rerouteKeepsModeAndOriginalDestination() {
    Rerouter.Request r = deviate();
    assertSame(OFF, r.start);
    assertSame(DEST, r.destination);
    assertEquals("motorcycle", r.profile);
    assertNull(gps(OFF, 6000, 5));
    Route.Guide replacement = trip.complete(r, alternative, 6500);
    assertSame(alternative, replacement.route);
    assertFalse(replacement.off);
    assertFalse(trip.fetching());
    assertNull(trip.status());
    assertNull(trip.complete(r, alternative, 7000));
  }

  @Test
  public void accuracyGapAndRejoinResetEvidence() {
    assertNull(gps(OFF, 0, 5));
    assertNull(gps(OFF, 2000, 5));
    assertNull(gps(OFF, 4000, 35));
    assertNull(gps(OFF, 6000, 5));
    assertNull(gps(OFF, 8000, 5));
    assertNull(gps(BACK, 10000, 5));
    assertNull(gps(OFF, 12000, 5));
    assertNull(gps(OFF, 14000, 5));
    assertNull(gps(OFF, 26000, 5));
    assertNull(gps(OFF, 28000, 5));
    assertNotNull(gps(OFF, 30000, 5));
  }

  @Test
  public void briefDeviationOrCloseParallelRoadDoesNotTrigger() {
    for (int t = 0; t < 20000; t += 2000) {
      assertNull(gps(new Point(21.001, 105.0003), t, 5));
    }
    assertFalse(guide.off);
    assertNull(gps(OFF, 20000, 5));
    assertNull(gps(OFF, 20200, 5));
    assertNull(gps(OFF, 20400, 5));
    assertNull(gps(BACK, 22000, 5));
  }

  @Test
  public void lateResponseAfterRejoinIsIgnored() {
    Rerouter.Request r = deviate();
    assertNull(gps(BACK, 6000, 5));
    assertFalse(trip.owns(r));
    assertNull(trip.complete(r, alternative, 6100));
    assertNull(trip.status());
  }

  @Test
  public void resetOrNewTripRejectsOldReply() {
    Rerouter.Request r = deviate();
    trip.reset();
    assertNull(trip.complete(r, alternative, 4010));
    assertNull(new Rerouter(DEST, "bike").complete(r, alternative, 4020));
  }

  @Test
  public void staleGpsRejectsReply() {
    Rerouter.Request r = deviate();
    assertNull(trip.complete(r, alternative, 12500));
    assertNull(trip.status());
  }

  @Test
  public void movedPastReturnedRouteDoesNotReplaceGuidance() {
    Rerouter.Request r = deviate();
    assertNull(gps(new Point(21.001, 105.0016), 6000, 5));
    assertNull(trip.complete(r, alternative, 6400));
    assertTrue(trip.status().contains("thử lại"));
  }

  @Test
  public void offlineBackoffAndRecovery() {
    Rerouter.Request r = deviate();
    assertNull(trip.complete(r, null, 5000));
    assertTrue(trip.status().contains("thử lại"));
    for (int t = 6000; t < 20000; t += 2000) assertNull(gps(OFF, t, 5));
    r = gps(OFF, 20000, 5);
    assertNotNull(r);
    assertNull(trip.complete(r, null, 21000));
    for (int t = 22000; t < 51000; t += 2000) assertNull(gps(OFF, t, 5));
    assertNotNull(gps(OFF, 52000, 5));
    assertNull(gps(BACK, 54000, 5));
    assertNull(trip.status());
  }

  @Test
  public void wrongWayOnSameRoadAndReturn() {
    assertNull(gps(new Point(21.003, 105), 0, 5));
    assertNull(gps(new Point(21.0025, 105), 2000, 5));
    assertNull(gps(new Point(21.0023, 105), 4000, 5));
    Rerouter.Request r = gps(new Point(21.0021, 105), 6000, 5);
    assertNotNull(r);
    assertNull(gps(new Point(21.0024, 105), 8000, 5));
    assertFalse(trip.owns(r));
  }

  @Test
  public void arrivalCancelsPending() {
    Rerouter.Request r = deviate();
    assertNull(gps(DEST, 6000, 5));
    assertTrue(guide.arrived);
    assertFalse(trip.owns(r));
  }
}
