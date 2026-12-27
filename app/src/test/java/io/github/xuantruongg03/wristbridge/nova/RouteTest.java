package io.github.xuantruongg03.wristbridge.nova;

import static org.junit.Assert.*;

import io.github.xuantruongg03.wristbridge.nova.Route.Point;
import java.io.StringReader;
import javax.xml.parsers.DocumentBuilderFactory;
import org.json.JSONException;
import org.junit.Test;
import org.xml.sax.InputSource;

public class RouteTest {
  private static final String BODY =
      """
      {"code":"Ok","routes":[{"duration":193,"legs":[{"steps":[
      {"maneuver":{"type":"depart"},"geometry":{"coordinates":[[105,21],[105,21.001]]}},
      {"name":"A","maneuver":{"type":"turn","modifier":"right"},
       "geometry":{"coordinates":[[105,21.001],[105.002,21.001]]}},
      {"maneuver":{"type":"arrive"},"geometry":{"coordinates":[[105.002,21.001]]}}
      ]}]}]}
      """;

  @Test
  public void parse() throws Exception {
    Route r = Route.parse(BODY);
    assertEquals(3, r.points.size());
    assertEquals(3, r.minutes);
    assertEquals(319, r.length, 1);
    assertEquals("Rẽ phải · A", r.cues.get(0).instruction);
    assertEquals("105.000000,21.000000", r.points.get(0).query());
  }

  @Test
  public void streetNamesFitTheWatchWithoutDroppingDistinctAliases() throws Exception {
    for (String road :
        new String[] {
          "Cách Mạng Tháng Tám; Đường Cách Mạng Tháng Tám",
          "Đường Cách Mạng Tháng Tám; Cách Mạng Tháng Tám",
          "Cách Mạng Tháng Tám; Cách Mạng Tháng Tám"
        }) {
      Route r = Route.parse(BODY.replace("A", road));
      assertEquals("Rẽ phải · Cách Mạng Tháng Tám", r.cues.get(0).instruction);
    }
    Route distinct = Route.parse(BODY.replace("A", "QL 1; Xa lộ Hà Nội"));
    assertEquals("Rẽ phải · QL 1; Xa lộ Hà Nội", distinct.cues.get(0).instruction);
  }

  @Test
  public void followAndArrive() throws Exception {
    Route.Guide g = new Route.Guide(Route.parse(BODY));
    assertTrue(g.update(new Point(21.0005, 105)).startsWith("56 m · Rẽ phải"));
    assertTrue(g.update(new Point(21.001, 105.001)).contains("Đến đích"));
    assertFalse(g.arrived);
    assertEquals("Đã đến đích", g.update(new Point(21.001, 105.002)));
    assertTrue(g.arrived);
  }

  @Test
  public void offRouteAndBack() throws Exception {
    Route.Guide g = new Route.Guide(Route.parse(BODY));
    assertTrue(g.update(new Point(21.05, 105)).startsWith("Lệch tuyến"));
    assertFalse(g.arrived);
    assertTrue(g.update(new Point(21, 105)).contains("Rẽ phải"));
    assertFalse(g.off);
  }

  @Test
  public void roundabout() throws Exception {
    String alt = BODY.replace("\"type\":\"turn\"", "\"type\":\"roundabout\",\"exit\":3");
    assertTrue(Route.parse(alt).cues.get(0).instruction.contains("lối ra 3"));
  }

  @Test
  public void exportTrack() throws Exception {
    var xml =
        DocumentBuilderFactory.newInstance()
            .newDocumentBuilder()
            .parse(new InputSource(new StringReader(Route.parse(BODY).gpx())));
    var pts = xml.getElementsByTagName("trkpt");
    assertEquals(3, pts.getLength());
    assertEquals("105.0020000", pts.item(2).getAttributes().getNamedItem("lon").getNodeValue());
  }

  @Test(expected = JSONException.class)
  public void noRoute() throws Exception {
    Route.parse("{\"code\":\"NoRoute\"}");
  }

  @Test(expected = IllegalArgumentException.class)
  public void invalidPoint() {
    new Point(91, 0);
  }
}
