package io.github.xuantruongg03.wristbridge.nova;

import static org.junit.Assert.*;

import java.io.IOException;
import java.util.*;
import org.json.*;
import org.junit.Test;

public class GoogleRoutesTest {
  private final Route.Point a = new Route.Point(10.7, 106.7), b = new Route.Point(10.71, 106.71);
  private final List<Route.Point> none = Collections.emptyList();

  @Test
  public void requestUsesMotorcycleAndNoSecretInBody() throws Exception {
    JSONObject req = GoogleRoutes.request(a, b, "motorcycle", none);
    assertEquals("TWO_WHEELER", req.getString("travelMode"));
    assertEquals("vi", req.getString("languageCode"));
    assertEquals("HIGH_QUALITY", req.getString("polylineQuality"));
    assertTrue(req.getBoolean("computeAlternativeRoutes"));
    assertFalse(req.has("intermediates"));
    assertFalse(req.has("key"));
    assertEquals("DRIVE", GoogleRoutes.request(a, b, "car", none).getString("travelMode"));
    assertEquals("WALK", GoogleRoutes.request(a, b, "foot", none).getString("travelMode"));
    assertEquals("BICYCLE", GoogleRoutes.request(a, b, "bike", none).getString("travelMode"));
    assertThrows(IllegalArgumentException.class, () -> GoogleRoutes.request(a, b, "other", none));
    assertEquals(
        "https://routes.googleapis.com/directions/v2:computeRoutes", GoogleRoutes.ENDPOINT);
    assertTrue(GoogleRoutes.MASK.contains("routes.legs.steps.polyline.encodedPolyline"));
  }

  @Test
  public void noAlternativesWithOrderedStops() throws Exception {
    List<Route.Point> stops =
        Arrays.asList(new Route.Point(10.702, 106.7), new Route.Point(10.707, 106.7));
    JSONObject req = GoogleRoutes.request(a, b, "car", stops);
    assertFalse(req.getBoolean("computeAlternativeRoutes"));
    JSONArray via = req.getJSONArray("intermediates");
    assertEquals(2, via.length());
    for (int i = 0; i < 2; i++)
      assertEquals(
          stops.get(i).lat,
          via.getJSONObject(i)
              .getJSONObject("location")
              .getJSONObject("latLng")
              .getDouble("latitude"),
          0);
    assertThrows(
        IllegalArgumentException.class,
        () -> GoogleRoutes.request(a, b, "car", Arrays.asList(a, b, a, b)));
  }

  private static JSONObject step(String encoded, String m, String text) throws Exception {
    return new JSONObject()
        .put("polyline", new JSONObject().put("encodedPolyline", encoded))
        .put(
            "navigationInstruction", new JSONObject().put("maneuver", m).put("instructions", text));
  }

  private static JSONObject leg(JSONObject... steps) throws Exception {
    return new JSONObject().put("steps", new JSONArray(Arrays.asList(steps)));
  }

  private static JSONObject option(String label, JSONObject... legs) throws Exception {
    return new JSONObject()
        .put("distanceMeters", 2220)
        .put("duration", "145.25s")
        .put("description", label)
        .put("warnings", new JSONArray().put("Test"))
        .put("legs", new JSONArray(Arrays.asList(legs)));
  }

  private static String reply(JSONObject... paths) throws Exception {
    return new JSONObject().put("routes", new JSONArray(Arrays.asList(paths))).toString();
  }

  private static String enc(int... coords) {
    StringBuilder line = new StringBuilder();
    for (int i = 0; i < coords.length; i++) {
      int d = coords[i] - (i < 2 ? 0 : coords[i - 2]);
      int value = (d << 1) ^ (d >> 31);
      while (value >= 32) {
        line.append((char) (63 + (32 | (value & 31))));
        value >>>= 5;
      }
      line.append((char) (63 + value));
    }
    return line.toString();
  }

  private static JSONObject north() throws Exception {
    return step(
        enc(1070000, 10670000, 1070500, 10670000, 1071000, 10670000), "DEPART", "Đi về phía Bắc");
  }

  private static JSONObject east() throws Exception {
    return step(enc(1071000, 10670000, 1071000, 10671000), "TURN_RIGHT", "Rẽ phải vào Lê Duẩn");
  }

  private static List<Route> options() throws Exception {
    return GoogleRoutes.parse(
        reply(
            option(
                "A",
                leg(
                    step(
                        enc(1070000, 10670000, 1070000, 10671000, 1071000, 10671000),
                        "DEPART",
                        ""))),
            option("B", leg(north(), east()))),
        Collections.emptyList());
  }

  @Test
  public void chosenGeometryAndManeuverReachSimulationAndWatch() throws Exception {
    List<Route> routes = options();
    assertEquals(2, routes.size());
    assertThrows(UnsupportedOperationException.class, routes::clear);
    Route selected = routes.get(1);
    assertEquals(90, routes.get(0).courseAt(0), 0.01);
    assertEquals(0, selected.courseAt(0), 0.01);
    assertTrue(selected.google);
    assertEquals("B", selected.description);
    assertEquals("Test", selected.warnings.get(0));
    assertEquals(4, selected.points.size());
    assertEquals(2, selected.minutes);
    assertEquals(2220, selected.reportedDistance);
    assertEquals(2, selected.cues.size());
    assertEquals("right", selected.cues.get(0).direction);
    assertEquals("Rẽ phải · Lê Duẩn", selected.cues.get(0).instruction);
    assertEquals(1111.95, selected.cues.get(0).offset, .1);
    assertEquals("finish", selected.cues.get(1).direction);
    RouteSimulation sim = new RouteSimulation(selected, "motorcycle", 0);
    sim.seek(selected.cues.get(0).offset - 291, 100);
    JSONObject prompt = new JSONObject(sim.prompt().encode(1, null, true));
    assertEquals("right", prompt.getString("dir"));
    assertEquals(291, prompt.getInt("meters"));
    assertSame(selected, sim.cursor.route);
    sim.seek(selected.cues.get(0).offset + 10, 200);
    assertEquals(90, sim.course(), .01);
  }

  @Test
  public void noFallbackOrRerouteEvenAfterLongDeviation() throws Exception {
    Route selected = options().get(1);
    Route.Guide guide = new Route.Guide(selected);
    Rerouter trip = new Rerouter(b, "motorcycle");
    Route.Point far = new Route.Point(10.706, 106.706);
    for (int i = 1; i <= 60; i++) {
      assertTrue(guide.update(far).contains("Lệch tuyến"));
      assertNull(trip.observe(guide, far, i * 2000, 4, i * 2000));
      assertFalse(trip.fetching());
    }
    guide.update(selected.pointAt(250));
    assertFalse(guide.off);
    assertSame(selected, guide.route);
    assertEquals(250, guide.progress, .02);
  }

  @Test
  public void preservesSeamsAndWaypoints() throws Exception {
    List<Route.Point> stops = Collections.singletonList(new Route.Point(10.71, 106.7));
    JSONObject second = east();
    second.getJSONObject("navigationInstruction").put("maneuver", "DEPART");
    String text = reply(option("long", leg(north()), leg(second)));
    Route r = GoogleRoutes.parse(text, stops).get(0);
    assertEquals(1, r.stops.size());
    assertEquals(1, r.stopOffsets.size());
    assertEquals("right", r.cues.get(0).direction);
    assertThrows(JSONException.class, () -> GoogleRoutes.parse(text, none));
  }

  @Test
  public void handlesTurnsAndPreservesRouteOrder() throws Exception {
    List<JSONObject> paths = new ArrayList<>();
    for (String m :
        Arrays.asList("ROUNDABOUT_RIGHT", "TURN_SLIGHT_LEFT", "UTURN_LEFT", "FORK_RIGHT")) {
      JSONObject turn = east();
      turn.getJSONObject("navigationInstruction").put("maneuver", m);
      paths.add(option(m, leg(north(), turn)));
    }
    List<Route> r = GoogleRoutes.parse(reply(paths.toArray(new JSONObject[0])), none);
    assertEquals(4, r.size());
    String[] expected = {"roundabout", "slight-left", "uturn", "slight-right"};
    for (int i = 0; i < 4; i++) assertEquals(expected[i], r.get(i).cues.get(0).direction);
  }

  @Test
  public void malformedResponseNeverCreatesAnotherRoute() throws Exception {
    assertThrows(GoogleRoutes.Failure.class, () -> GoogleRoutes.parse("{}", none));
    for (String broken : Arrays.asList("", "!", "~~", "???", "????????")) {
      JSONObject bad = option("bad", leg(step(broken, "DEPART", "")));
      assertThrows(JSONException.class, () -> GoogleRoutes.parse(reply(bad), none));
      assertEquals(
          "B",
          GoogleRoutes.parse(reply(bad, option("B", leg(north(), east()))), none)
              .get(0)
              .description);
    }
    assertFalse(GoogleRoutes.message(new IOException("secret")).contains("secret"));
    assertTrue(GoogleRoutes.httpFailure(429).getMessage().contains("hạn mức"));
    assertTrue(GoogleRoutes.httpFailure(403).getMessage().contains("khóa"));
  }
}
