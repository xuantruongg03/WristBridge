package io.github.xuantruongg03.wristbridge.nova;

import static org.junit.Assert.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import org.json.*;
import org.junit.Test;

public class CameraFileTest {
  private static List<CameraFile.Camera> parse(String s) throws IOException {
    return CameraFile.parse(new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8)));
  }

  private static Route line(boolean reverse) {
    Route r = new Route();
    for (int i = 0; i <= 10; i++) {
      r.points.add(new Route.Point(21 + (reverse ? 10 - i : i) * .001, 105));
      r.along.add(r.points.get(0).distance(r.points.get(i)));
    }
    r.length = r.along.get(10);
    r.cues.add(new Route.Cue(r.length, "Đến đích", "finish"));
    return r;
  }

  @Test
  public void optionalDirectionUtf8AndGeoJsonOrder() throws Exception {
    var csv = parse("\uFEFFlat;lon;type;bearing\r\n21.002;105;red_light;\r\n21.003;105;speed;358");
    assertEquals(-1, csv.get(0).bearing());
    assertEquals(358, csv.get(1).bearing());
    var points =
        parse(
            "{\"type\":\"FeatureCollection\",\"features\":[{\"type\":\"Feature\",\"geometry\":{\"type\":\"Point\",\"coordinates\":[105,21.002]},\"properties\":{\"type\":\"red_light\",\"bearing\":null,\"name\":\"Đèn"
                + " đỏ\"}}]}");
    assertEquals(0, csv.get(0).point().distance(points.get(0).point()), .01);
    assertEquals(2, points.get(0).kind());
    assertEquals(-1, points.get(0).bearing());
  }

  @Test
  public void corridorDirectionAndDedupAgainstOtherSources() throws Exception {
    var file =
        parse(
            "lat,lon,type,bearing\n"
                + "21.002,105,speed,358\n"
                + "21.0021,105,speed,\n"
                + "21.006,105,red_light,180\n"
                + "21.004,105.0004,speed,0\n"
                + "21.008,105,red_light,");
    Route r = line(false);
    RoadAtlas base = r.roads;
    base.local(r, Map.of("21.0081,105", 2));
    RoadAtlas next = base.withCameras(r, file);
    assertEquals(2, next.cameraCount());
    assertEquals(1, next.importedCount());
    assertEquals(1, base.cameraCount());
    assertSame(base, next.withCameras(r, List.of()));
    assertEquals(1, next.withCameras(r, parse("lat,lon,type\n22,106,speed")).cameraCount());
    Route reverse = line(true);
    var alt = reverse.roads.withCameras(reverse, file);
    assertEquals(3, alt.cameraCount());
    assertEquals(2, Collections.frequency(alt.hazards().values(), 2));
  }

  @Test
  public void newSourceReachesXiaomiAndZeppAndRequiresReliableGps() throws Exception {
    Route r = line(false);
    r.roads = r.roads.withCameras(r, parse("lat,lon,type\n21.002,105,red_light"));
    Route.Guide guide = new Route.Guide(r);
    guide.update(r.points.get(0));
    RoadAtlas.Session session = new RoadAtlas.Session();
    assertEquals("", session.update(guide, 10, 30, 200).warn);
    assertEquals("", session.update(guide, 10, 5, 9001).warn);
    RoadAtlas.State state = session.update(guide, 10, 5, 200);
    assertTrue(state.alarm);
    var prompt = new WatchTurns(r, "motorcycle").update(guide, "Đi thẳng", null, 5, 200);
    prompt.road = state;
    var msg = new JSONObject(prompt.encode(1, "map"));
    assertTrue(msg.getBoolean("alarm"));
    assertTrue(msg.getString("warn").contains("đèn đỏ"));
    assertFalse(session.update(guide, 10, 5, 500).alarm);
    assertTrue(ZeppTrack.guide(r).contains("|2"));
    guide.update(r.points.get(3));
    assertEquals("", session.update(guide, 10, 5, 500).warn);
  }

  @Test
  public void rejectEntireInvalidFileAndKeepOldSnapshot() throws Exception {
    File folder = Files.createTempDirectory("wb-camera").toFile();
    File store = new File(folder, "user.csv");
    try {
      CameraFile.replace(store, parse("lat,lon,type\n21.002,105,speed"));
      for (String broken :
          List.of(
              "",
              "lat,lon,type",
              "lat,lon,type\n91,105,speed",
              "lat,lon,type\nNaN,105,speed",
              "lat,lon,type\n21,105,speed\n23,105,unknown",
              "lat,lon,type,bearing\n23,105,speed,360",
              "lat,lon,type,bearing\n23,105,speed,-1",
              "{\"type\":\"FeatureCollection\",\"features\":[]}",
              "{".repeat(25000),
              "lat,lon,type\n" + "21,105,speed\n".repeat(CameraFile.MAX_POINTS + 1),
              " ".repeat(CameraFile.MAX_BYTES + 1))) {
        assertThrows(IOException.class, () -> CameraFile.replace(store, parse(broken)));
        assertEquals(1, CameraFile.read(store).get(0).kind());
      }
      CameraFile.replace(store, parse("lat,lon,type\n21.004,105,red_light"));
      assertEquals(2, CameraFile.read(store).get(0).kind());
    } finally {
      Files.deleteIfExists(store.toPath());
      Files.deleteIfExists(folder.toPath());
    }
  }

  @Test
  public void longSegmentAndTenThousandRecords() throws Exception {
    Route r = line(false);
    r.points.subList(1, 10).clear();
    r.along.subList(1, 10).clear();
    String csv =
        "lat,lon,type,bearing\n" + "21.34,104,speed,0\n".repeat(9999) + "21.005,104.99999,speed,10";
    var points = parse(csv);
    assertEquals(CameraFile.MAX_POINTS, points.size());
    assertEquals(1, r.roads.withCameras(r, points).importedCount());
    Thread.currentThread().interrupt();
    try {
      assertThrows(InterruptedIOException.class, () -> r.roads.withCameras(r, points));
    } finally {
      Thread.interrupted();
    }
  }
}
