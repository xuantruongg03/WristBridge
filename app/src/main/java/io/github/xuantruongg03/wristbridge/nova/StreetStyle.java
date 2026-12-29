package io.github.xuantruongg03.wristbridge.nova;

/** High contrast road maps. Same OpenMapTiles layers and colours on MapView and the S5 snapshot. */
final class StreetStyle {
  private StreetStyle() {}

  static boolean dark(int mode, int hour) {
    return mode == 2 || (mode == 0 && (hour < 6 || hour >= 18));
  }

  // Draw all casings before road fills so intersecting arms join at the centre.
  private static final String TEMPLATE =
      """
{
  "version":8,
  "glyphs":"https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf",
  "sources":{"osm":{"type":"vector","url":"https://tiles.openfreemap.org/planet"}},
  "layers":[
    {"id":"land","type":"background","paint":{"background-color":"@land"}},
    {"id":"parks","type":"fill","source":"osm","source-layer":"landuse","filter":["in","class","park","wood","grass","cemetery","recreation_ground"],"paint":{"fill-color":"@park"}},
    {"id":"water","type":"fill","source":"osm","source-layer":"water","paint":{"fill-color":"@water"}},
    @details
    {"id":"road-edge","type":"line","source":"osm","source-layer":"transportation","filter":["in","class","motorway","trunk","primary","secondary","tertiary","minor","service","motorway_link","trunk_link","primary_link","secondary_link","tertiary_link","track"],
      "layout":{"line-join":"round","line-cap":"round"},
      "paint":{"line-color":"@edge","line-width":["interpolate",["linear"],["zoom"],10,0.5,13,2,15,4.4,17,8,19,20]}},
    {"id":"side-roads","type":"line","source":"osm","source-layer":"transportation","filter":["in","class","minor","service","tertiary","tertiary_link","track"],
      "layout":{"line-join":"round","line-cap":"round"},
      "paint":{"line-color":"@road","line-width":["interpolate",["linear"],["zoom"],10,0.2,13,1.2,15,2.7,17,5.8,19,17]}},
    {"id":"main-roads","type":"line","source":"osm","source-layer":"transportation","filter":["in","class","motorway","trunk","primary","secondary","motorway_link","trunk_link","primary_link","secondary_link"],
      "layout":{"line-join":"round","line-cap":"round"},
      "paint":{"line-color":"@main","line-width":["interpolate",["linear"],["zoom"],6,0.6,12,1.8,15,3.6,17,7.2,19,19]}},
    {"id":"names","type":"symbol","source":"osm","source-layer":"transportation_name","minzoom":12,
      "layout":{"symbol-placement":"line","text-field":["coalesce",["get","name:vi"],["get","name"],""],"text-font":["Noto Sans Regular"],"text-size":12,"symbol-spacing":250,"text-padding":5,"text-max-angle":32,"text-offset":[0,-0.84]},
      "paint":{"text-color":"@label","text-halo-color":"@halo","text-halo-width":1.6}},
    {"id":"places","type":"symbol","source":"osm","source-layer":"place","maxzoom":15,
      "layout":{"text-field":["coalesce",["get","name:vi"],["get","name"],""],"text-font":["Noto Sans Regular"],"text-size":14,"text-padding":10},
      "paint":{"text-color":"@label","text-halo-color":"@halo","text-halo-width":1.6}}
  ]
}
""";
  private static final String DETAILS =
      """
    {"id":"buildings","type":"fill","source":"osm","source-layer":"building","minzoom":14,
     "paint":{"fill-color":"@brick","fill-opacity":0.72}},
    {"id":"paths","type":"line","source":"osm","source-layer":"transportation","minzoom":14,
     "filter":["in","class","path","pedestrian","footway","cycleway"],
     "paint":{"line-color":"@edge","line-width":1.4,"line-dasharray":[2,2]}},
""";

  private static String palette(boolean night, boolean full) {
    return TEMPLATE
        .replace("@details", full ? DETAILS : "")
        .replace("@land", night ? "#142433" : "#c6d3d5")
        .replace("@park", night ? "#16433d" : "#acdbb3")
        .replace("@water", night ? "#0a4666" : "#80c6f4")
        .replace("@brick", night ? "#243946" : "#bfcacb")
        .replace("@edge", night ? "#08141e" : "#788e9a")
        .replace("@road", night ? "#8caaba" : "#ffffff")
        .replace("@main", night ? "#f6cb72" : "#ffce71")
        .replace("@label", night ? "#f3f9fd" : "#263948")
        .replace("@halo", night ? "#122332" : "#f9ffff");
  }

  private static final String[] STYLES = {
    palette(false, false), palette(false, true), palette(true, false), palette(true, true)
  };

  static String json(boolean dark, boolean full) {
    return STYLES[(dark ? 2 : 0) + (full ? 1 : 0)];
  }
}
