package io.github.xuantruongg03.wristbridge.nova;

import static org.junit.Assert.*;

import org.json.JSONObject;
import org.junit.Test;

public class WatchPowerTest {
  @Test
  public void pageLeaseIsBoundedAndOrdered() throws Exception {
    WatchPower policy = new WatchPower();
    JSONObject hint = new JSONObject().put("v", 1).put("mapVisible", 0).put("at", 1000L);
    assertFalse(policy.hidden(0));
    assertTrue(policy.visibility(hint, 100));
    assertTrue(policy.hidden(45099));
    assertFalse(policy.hidden(45100));
    assertTrue(policy.visibility(hint.put("at", 2000), 50000));
    assertTrue(policy.visibility(hint.put("at", 3000), 80000));
    assertTrue(policy.hidden(100000));
    assertFalse(policy.visibility(hint.put("at", 2000).put("mapVisible", 1), 100001));
    assertFalse(policy.visibility(hint.put("at", 4000).put("mapVisible", "1"), 100002));
    assertTrue(policy.hidden(100002));
    assertTrue(policy.visibility(hint.put("mapVisible", 1), 100003));
    assertFalse(policy.hidden(100003));
    policy.reset();
    assertTrue(policy.visibility(hint.put("mapVisible", 0).put("at", 1), 100004));
    policy.enabled = false;
    assertFalse(policy.hidden(100005));
  }

  private int requests(boolean saving, double left) {
    WatchPlan plan = new WatchPlan(3);
    plan.saving = saving;
    int count = 0;
    for (int i = 0; i < 60; i++) {
      long time = i * 1000;
      assertTrue(plan.fix(new Route.Point(10 + i * 5.0 / 111195, 106), time, 5, time, 0, left));
      WatchPlan.Frame frame = plan.take(time, false);
      if (frame != null) {
        count++;
        plan.delivered(frame);
      }
      assertEquals(time, plan.current(time).time);
      assertTrue(plan.coversLatest(plan.visibleFrame(), time));
    }
    return count;
  }

  @Test
  public void deferStraightButNotApproach() {
    assertEquals(20, requests(false, 600));
    assertEquals(6, requests(true, 600));
    assertEquals(20, requests(true, 140));
  }

  @Test
  public void upgradeZoomCornerSpeedAndBounds() {
    WatchPlan plan = new WatchPlan(3);
    plan.saving = true;
    Route.Point start = new Route.Point(10, 106);
    plan.fix(start, 0, 5, 0, 0);
    plan.firstDelivered(plan.take(0, false));
    WatchPlan.Frame detail = plan.take(1, false);
    assertNotNull(detail);
    plan.delivered(detail);
    assertTrue(plan.setLevel(2));
    plan.delivered(plan.take(100, false));
    plan.fix(new Route.Point(10.00016, 106), 2100, 5, 2100, 90);
    WatchPlan.Frame corner = plan.take(2100, false);
    assertNotNull(corner);
    plan.delivered(corner);
    plan.fix(new Route.Point(10.00016, 106.0014), 5100, 5, 5100, 90);
    assertNotNull(plan.take(5100, false));
  }
}
