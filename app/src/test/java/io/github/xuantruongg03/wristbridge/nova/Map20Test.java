package io.github.xuantruongg03.wristbridge.nova;

import static org.junit.Assert.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONObject;
import org.junit.Test;

public class Map20Test {
  @Test
  public void mapCoordinatesAreConsistentForEveryHeading() {
    Route.Point center = new Route.Point(10.771274, 106.694621);
    for (int degree = 0; degree < 360; degree++) {
      WatchPlan.Frame frame = new WatchPlan.Frame(center, 1000, 6, degree).lookAhead();
      GoogleTiles.Grid g = GoogleTiles.Grid.watch(frame);
      assertTrue(g.w * g.h <= 9);
      assertTrue(g.x <= g.tx(center.lon) && g.x + g.w >= g.tx(center.lon));
      assertTrue(g.y <= g.ty(center.lat) && g.y + g.h >= g.ty(center.lat));
      assertEquals(center.lon, g.lon(g.tx(center.lon)), 1e-8);
      assertEquals(center.lat, g.lat(g.ty(center.lat)), 1e-8);
      assertEquals(240, frame.watchX(center));
      assertEquals(267, frame.watchY(center));
      Route.Point p = new Route.Point(10.7718, 106.695);
      double x = (g.tx(p.lon) - g.tx(frame.center.lon)) * frame.world / g.scale;
      double y = (g.ty(p.lat) - g.ty(frame.center.lat)) * frame.world / g.scale;
      double a = Math.toRadians(degree);
      assertEquals(frame.x(p), 180 + x * Math.cos(a) + y * Math.sin(a), 1e-6);
      assertEquals(frame.y(p), 180 - x * Math.sin(a) + y * Math.cos(a), 1e-6);
    }
  }

  @Test
  public void freshnessPreventsReusingPrivateExpiredOrUncacheableResponses() {
    assertEquals(0, GoogleTiles.lifetime("no-store, max-age=36", 0));
    assertEquals(0, GoogleTiles.lifetime("private, max-age=36,no-cache", 0));
    assertEquals(0, GoogleTiles.lifetime("max-age=100", 110));
    assertEquals(0, GoogleTiles.lifetime(null, 0));
    assertEquals(95000, GoogleTiles.lifetime("private, max-age=100", 5));
    assertEquals(300000, GoogleTiles.lifetime("public,max-age=90000", 0));
    assertFalse(GoogleTiles.validKey("https://foo.com?a=b"));
    assertThrows(
        IllegalArgumentException.class, () -> GoogleTiles.Grid.view(120, -10, -120, 0, 17, 16));
  }

  private GoogleTiles.Response json(String s) {
    return new GoogleTiles.Response(s.getBytes(StandardCharsets.UTF_8), GoogleTiles.now() + 120000);
  }

  @Test
  public void sessionViewportMaximumZoomAndAttributionAreBoundToImage() throws Exception {
    AtomicInteger opens = new AtomicInteger(), loads = new AtomicInteger();
    GoogleTiles g =
        new GoogleTiles(
            (path, post) -> {
              if (path.equals("/v1/createSession")) {
                opens.incrementAndGet();
                assertEquals("satellite", new JSONObject(post).getString("mapType"));
                return json("{session:'abc+123',expiry:4102444800,tileWidth:256,tileHeight:256}");
              }
              assertTrue(path.contains("session=abc%2B123"));
              if (path.startsWith("/tile/v1/viewport?")) {
                return json("{copyright:'© Provider',maxZoomRects:[{maxZoom:15}]}");
              }
              assertTrue(path.startsWith("/v1/2dtiles/15/"));
              loads.incrementAndGet();
              return json("pixel");
            });
    try {
      GoogleTiles.Grid grid = GoogleTiles.Grid.view(106.69, 10.77, 106.691, 10.771, 18, 16);
      GoogleTiles.Photo image = g.load(grid);
      assertEquals(15, image.grid.zoom);
      assertEquals("© Provider", image.credit.source);
      assertTrue(image.credit.fits());
      assertEquals(60, image.credit.seconds());
      assertFalse(image.credit.fields().contains("abc"));
      assertTrue(image.credit.fields().contains("Provider"));
      g.load(grid);
      assertEquals(1, opens.get());
      assertEquals(image.images.length, loads.get());
    } finally {
      g.close();
    }
    assertThrows(InterruptedIOException.class, g::open);
  }

  @Test
  public void missingAttributionStopsBeforeTiles() throws Exception {
    GoogleTiles source =
        new GoogleTiles(
            (path, post) -> {
              if (post != null)
                return json("{session:'abc',expiry:4102444800,tileWidth:256,tileHeight:256}");
              assertTrue(path.startsWith("/tile/v1/viewport?"));
              return json("{copyright:''}");
            });
    try {
      assertThrows(
          IOException.class, () -> source.load(GoogleTiles.Grid.view(106, 10, 107, 11, 12, 16)));
    } finally {
      source.close();
    }
  }

  @Test
  public void directionalDemoSwitchAndOverlayAreIndependent() throws Exception {
    String[] directions = {"left", "right", "roundabout", "uturn"};
    for (int i = 0; i < 4; i++) {
      WatchTurns.Prompt p = WatchTurns.sample(i);
      JSONObject on = new JSONObject(p.encode(1, null, true)),
          off = new JSONObject(p.encode(2, null, false));
      assertEquals(1, on.getInt("byDir"));
      assertTrue(on.getInt("pulse") > 0);
      assertEquals(0, off.getInt("pulse"));
      assertEquals(directions[i], off.getString("dir"));
      assertEquals(50, off.getInt("meters"));
      p.simulation = true;
      assertEquals(0, new JSONObject(p.encode(3, null, true)).getInt("pulse"));
    }
    MapsNotice msg = MapsNotice.parse("40 m", "Rẽ trái", "10 phút");
    assertEquals(1, new JSONObject(msg.encode(20, true)).getInt("byDir"));
    assertEquals(0, new JSONObject(msg.encode(21, false)).getInt("pulse"));
  }

  @Test
  public void lateImageCannotReplaceTheLatestPosition() {
    WatchPlan plan = new WatchPlan(3);
    Route.Point start = new Route.Point(10.77, 106.69), mid = new Route.Point(10.776, 106.695);
    plan.fix(start, 1000, 5, 1000, 0, 30);
    WatchPlan.Frame first = plan.take(1000, false);
    assertTrue(plan.coversLatest(first, 1000));
    plan.fix(mid, 6000, 5, 6000, 90, 30);
    assertFalse(plan.coversLatest(first, 6000));
    WatchPlan.Frame fresh = plan.take(6001, false);
    assertTrue(plan.coversLatest(fresh, 6002));
    assertFalse(plan.coversLatest(fresh, 19000));
    assertTrue(WatchPlan.zoom(80, 40) < WatchPlan.zoom(8, 40));
  }
}
