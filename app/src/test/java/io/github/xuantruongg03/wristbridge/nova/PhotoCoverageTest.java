package io.github.xuantruongg03.wristbridge.nova;

import static org.junit.Assert.*;

import org.json.JSONArray;
import org.junit.Test;

public class PhotoCoverageTest {
  private final Route.Point origin = new Route.Point(10.7740, 106.697);

  private static WatchPlan plan() {
    WatchPlan p = new WatchPlan(3);
    p.adaptive = p.centered = true;
    return p;
  }

  @Test
  public void lateFrameBeforePasteurIsStillUsableAfterDirectionChanges() {
    WatchPlan p = plan();
    p.fix(origin, 0, 5.8, 0, 54, 380);
    WatchPlan.Frame pending = p.take(0, false);
    Route.Point now = new Route.Point(10.775361, 106.698625);
    p.fix(now, 28000, 5.8, 28000, 42, 214);
    assertFalse(p.superseded(28000));
    assertTrue(p.coversLatest(pending, 28000));
    assertTrue(240 - pending.watchY(now) > 45);
    p.adaptive = false;
    assertFalse(p.coversLatest(pending, 28000));
    p.adaptive = true;
    p.setLevel(1);
    assertFalse(p.coversLatest(pending, 28000));
  }

  @Test
  public void everyCornerRemainsValidOnlyInsideTheCropWindow() {
    assertTrue(WatchPlan.covered(158, 322));
    assertFalse(WatchPlan.covered(157, 240));
    assertFalse(WatchPlan.covered(240, 323));
    WatchPlan p = plan();
    p.fix(origin, 0, 8, 0, 355);
    WatchPlan.Frame f = p.take(0, false);
    p.fix(origin, 3000, 8, 3000, 88);
    assertTrue(p.coversLatest(f, 3000));
    assertFalse(p.superseded(3000));
    p.fix(new Route.Point(10.78, 106.698), 4000, 8, 4000, 88);
    assertFalse(p.coversLatest(f, 4000));
    assertFalse(p.coversFirst(f, 4000));
    assertTrue(p.superseded(4000));
  }

  @Test
  public void slowReceiptsReserveTravelDuringTheNextTransfer() {
    for (double speed : new double[] {5.8, 12, 20, 58})
      for (int level = -2; level <= 2; level++) {
        WatchPlan p = plan();
        p.observeDelivery(14000);
        p.setLevel(level);
        p.fix(origin, 0, speed, 0, 0, 45);
        WatchPlan.Frame f = p.take(0, false);
        Route.Point moved = new Route.Point(origin.lat + speed * 16 / 111195, origin.lon);
        assertTrue(Math.abs(f.watchY(moved) - 240) <= 41);
        assertEquals(level, f.level);
      }
  }

  @Test
  public void outlineFollowsARealRightTurnAndNeverInventsAnOffRoutePath() throws Exception {
    Route r = new Route();
    r.points.add(origin);
    r.points.add(new Route.Point(origin.lat + .0007, origin.lon));
    r.points.add(new Route.Point(origin.lat + .0007, origin.lon + .004));
    r.along.add(0d);
    for (int i = 1; i < r.points.size(); i++) {
      r.length += r.points.get(i - 1).distance(r.points.get(i));
      r.along.add(r.length);
    }
    WatchPlan p = plan();
    p.fix(origin, 0, 6, 0, 0, 77);
    WatchPlan.Frame f = p.take(0, false);
    JSONArray dots = WatchPlan.trace(r, 0, f);
    assertTrue(dots.length() > 15 && dots.length() <= 34);
    assertEquals("[240,240]", dots.getJSONArray(0).toString());
    assertEquals("[240,232]", dots.getJSONArray(1).toString());
    assertTrue(dots.getJSONArray(15).getInt(0) > 265);
    assertTrue(dots.toString().length() <= 341);
    assertEquals(0, WatchPlan.trace(r, -1, f).length());
    assertEquals(0, WatchPlan.trace(r, r.length, f).length());
  }

  @Test
  public void diagnosticDistinguishesFailuresAndStaleReceipts() {
    assertEquals(
        "Ảnh gần nhất · Dựng < 0,1 s · Gửi 4,7 s", WatchPlan.receipt(65, 4655, true, true));
    assertEquals(
        "Chưa xác nhận · Dựng 1,1 s · Chờ 18,0 s", WatchPlan.receipt(1100, 18000, false, false));
    assertTrue(WatchPlan.receipt(121, 1988, true, false).startsWith("Đã bỏ ảnh cũ"));
  }
}
