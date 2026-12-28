package io.github.xuantruongg03.wristbridge.nova;

import static org.junit.Assert.*;

import io.github.xuantruongg03.wristbridge.nova.Route.Point;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPOutputStream;
import org.junit.Test;

public class VersionOneTest {
  static final Point a = new Point(21, 105), b = new Point(21.002, 105);

  @Test
  public void firstFrameDoesNotStarveOnTurnAndImmediatelyUpgrades() {
    WatchPlan p = new WatchPlan(10);
    p.fix(a, 1000, 0, 1000, 0);
    WatchPlan.Frame first = p.take(1000, false);
    assertNotNull(first);
    p.fix(a, 1200, 0, 1200, 63);
    assertTrue(p.coversFirst(first, 1200));
    assertFalse(p.coversLatest(first, 1200));
    p.firstDelivered(first);
    assertEquals(63, p.take(1200, false).heading, 0);
    assertNull(p.take(1300, false));
    p.setNorth(true);
    assertFalse(p.coversFirst(first, 1300));
    assertFalse(p.coversFirst(first, 14200));
  }

  @Test
  public void firstFrameNeverMovesBackFromOutsideViewport() {
    WatchPlan p = new WatchPlan(3);
    p.fix(a, 0, 0, 0);
    WatchPlan.Frame f = p.take(0, false);
    p.fix(new Point(21.01, 105), 500, 0, 500);
    assertFalse(p.coversFirst(f, 500));
  }

  @Test
  public void selectedRouteNeverSubmitsDeviation() {
    Route r = new Route();
    r.locked = true;
    r.points.addAll(Arrays.asList(a, b));
    r.along.addAll(Arrays.asList(0., a.distance(b)));
    r.length = a.distance(b);
    Route.Guide guide = new Route.Guide(r);
    Rerouter rr = new Rerouter(b, "car");
    Point elsewhere = new Point(21.001, 105.005);
    for (int time = 0; time < 26000; time += 2000) {
      guide.update(elsewhere);
      assertTrue(guide.off);
      assertNull(rr.observe(guide, elsewhere, time, 1, time));
    }
    assertFalse(rr.fetching());
  }

  @Test
  public void costingAndVietnameseSearch() throws Exception {
    String json =
        java.net.URLDecoder.decode(
            Services.valhalla(a, b, Collections.emptyList(), true, new Options(0, 7), true, false),
            "UTF-8");
    assertTrue(json.contains("\"costing\":\"motorcycle\""));
    assertTrue(json.contains("\"shortest\":true"));
    assertTrue(json.contains("\"exclude_unpaved\":true"));
    assertEquals("duong ly tu trong", Services.fold("Đường Lý Tự Trọng"));
    assertTrue(Services.hopper("https://example.org/", a, b).contains("profile=motorcycle"));
    assertThrows(IOException.class, () -> Services.hopper("http://example.org", a, b));
  }

  static void edge(DataOutputStream d, int way, int bits, int kind, int from, int to)
      throws Exception {
    byte[] name = "Lý Tự Trọng".getBytes(StandardCharsets.UTF_8);
    d.writeInt(way);
    d.writeByte(bits);
    d.writeByte(kind);
    d.writeByte(name.length);
    d.write(name);
    for (int n : new int[] {from, to}) {
      d.writeInt(n);
      d.writeInt(2100000 + (n == 4 ? 100 : (n - 1) * 100));
      d.writeInt(10500000 + (n == 4 ? 150 : 0));
    }
  }

  static LocalMap data(int flags, int kind, int rule) throws Exception {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(bytes))) {
      out.writeInt(rule == 0 ? 0 : 1);
      if (rule != 0) {
        out.writeInt(2);
        out.writeInt(1);
        out.writeInt(2);
        out.writeByte(rule);
      }
      edge(out, 1, 5, 3, 1, 2);
      edge(out, 2, flags, kind, 2, 3);
      edge(out, 3, 5, 5, 2, 4);
      edge(out, 4, 5, 5, 4, 3);
    }
    LocalMap map = new LocalMap();
    map.read(new ByteArrayInputStream(bytes.toByteArray()));
    return map;
  }

  static Route plan(LocalMap map, String mode, int bits) throws Exception {
    return map.plan(a, b, mode, Collections.emptyList(), new Options(0, bits), 0);
  }

  @Test
  public void topologyAndRestriction() throws Exception {
    LocalMap map = data(5, 3, 2);
    assertEquals(4, plan(map, "motorcycle", 0).points.size());
    assertEquals(3, plan(map, "car", 0).points.size());
    assertEquals(1, Services.nearby(map, a, "ly tu trong").size());
    assertThrows(
        IOException.class,
        () -> map.plan(b, a, "car", Collections.emptyList(), new Options(0, 0), 0));
    assertEquals(4, plan(data(5, 0, 0), "motorcycle", 0).points.size());
    assertEquals(4, plan(data(5 | 16, 3, 0), "car", 1).points.size());
    assertEquals(4, plan(data(5 | 32, 3, 0), "motorcycle", 2).points.size());
    assertThrows(IOException.class, () -> plan(map, "bike", 0));
  }

  @Test
  public void compareDistinctGeometries() throws Exception {
    LocalMap data = data(5, 3, 2);
    Route direct = plan(data, "car", 0), other = plan(data, "motorcycle", 0);
    direct.seconds = 100;
    other.seconds = 80;
    List<Route> list = Arrays.asList(other, direct, direct);
    assertEquals(2, Services.rank(list, new Options(1, 0)).size());
    assertSame(other, Services.rank(list, new Options(1, 0)).get(0));
    assertSame(direct, Services.rank(list, new Options(0, 0)).get(0));
    assertSame(direct, Services.rank(list, new Options(3, 0)).get(0));
    other.toll = true;
    assertSame(direct, Services.rank(list, new Options(1, 1)).get(0));
  }
}
