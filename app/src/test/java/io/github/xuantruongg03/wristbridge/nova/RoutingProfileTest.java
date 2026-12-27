package io.github.xuantruongg03.wristbridge.nova;

import static org.junit.Assert.*;

import io.github.xuantruongg03.wristbridge.nova.Route.Point;
import java.net.URLDecoder;
import org.json.*;
import org.junit.Test;

public class RoutingProfileTest {
  private static final Point START = new Point(21.02821, 105.85081);
  private static final Point END = new Point(21.034, 105.842);
  private static final String BODY =
      """
      {"code":"Ok","routes":[{"weight_name":"motorcycle","duration":120,"legs":[{"steps":[
      {"maneuver":{"type":"depart"},"intersections":[{"classes":["toll"]}],
      "geometry":{"coordinates":[[105.85081,21.02821],[105.842,21.034]]}}
      ]}]}]}
      """;

  @Test
  public void motorcycleUsesValhallaAndPrefersLocalRoads() throws Exception {
    String url = Services.endpoint(START, END, "motorcycle");
    assertTrue(url.startsWith("https://valhalla1.openstreetmap.de/route?json="));
    JSONObject body =
        new JSONObject(URLDecoder.decode(url.substring(url.indexOf('=') + 1), "UTF-8"));
    assertEquals("motorcycle", body.getString("costing"));
    assertEquals(
        0,
        body.getJSONObject("costing_options").getJSONObject("motorcycle").getInt("use_highways"));
    assertEquals("geojson", body.getString("shape_format"));
    assertEquals("osrm", body.getString("format"));
    assertEquals(START.lat, body.getJSONArray("locations").getJSONObject(0).getDouble("lat"), 0);
    assertEquals(END.lon, body.getJSONArray("locations").getJSONObject(1).getDouble("lon"), 0);
    Route r = Route.parse(BODY, true);
    assertEquals(0, START.distance(r.points.get(0)), 0.001);
  }

  @Test
  public void otherProfilesStillUseOriginalService() throws Exception {
    for (String mode : new String[] {"car", "bike", "foot"}) {
      String url = Services.endpoint(START, END, mode);
      assertTrue(url.startsWith("https://routing.openstreetmap.de/routed-" + mode + "/"));
      assertTrue(url.contains(START.query() + ";" + END.query()));
    }
    assertNotNull(Route.parse(BODY.replace("toll", "motorway")));
  }

  @Test(expected = Route.Motorway.class)
  public void flaggedMotorwaysRejectedOnMotorcycle() throws Exception {
    Route.parse(BODY.replace("toll", "motorway"), true);
  }

  @Test(expected = JSONException.class)
  public void noCarFallback() throws Exception {
    Route.parse(BODY.replace("motorcycle", "auto"), true);
  }

  @Test(expected = IllegalArgumentException.class)
  public void unknownProfileRejected() throws Exception {
    Services.endpoint(START, END, "moto");
  }
}
