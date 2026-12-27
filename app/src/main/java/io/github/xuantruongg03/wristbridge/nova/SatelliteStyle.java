package io.github.xuantruongg03.wristbridge.nova;

/** Personal use. The 2025 EOX mosaic is CC BY-NC-SA. No camera position or API key in the style. */
final class SatelliteStyle {
  static final String ATTRIBUTION =
      "EOxCloudless https://cloudless.eox.at by EOX IT Services GmbH (Contains modified Copernicus"
          + " Sentinel data 2025)";
  static final String JSON =
      """
{
  "version":8,
  "glyphs":"https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf",
  "sources":{
    "earth":{"type":"raster","tileSize":256,"minzoom":0,"maxzoom":14,
      "tiles":["https://tiles.maps.eox.at/wmts/1.0.0/s2cloudless-2025_3857/default/g/{z}/{y}/{x}.jpg"],
      "attribution":"<a href='https://maps.eox.at'>EOX</a> · Copernicus Sentinel 2025 · CC BY-NC-SA 4.0"},
    "osm":{"type":"vector","url":"https://tiles.openfreemap.org/planet"}
  },
  "layers":[
    {"id":"base","type":"background","paint":{"background-color":"#101922"}},
    {"id":"earth","type":"raster","source":"earth","paint":{"raster-brightness-max":0.74,"raster-saturation":-0.12,"raster-fade-duration":0}},
    {"id":"outlines","type":"line","source":"osm","source-layer":"transportation","minzoom":12,
      "filter":["in","class","motorway","trunk","primary","secondary","tertiary","minor","service","motorway_link"],
      "paint":{"line-color":"#0d151b","line-opacity":0.77,"line-width":["interpolate",["linear"],["zoom"],12,1.2,16,6,19,18]}},
    {"id":"streets","type":"line","source":"osm","source-layer":"transportation","minzoom":12,
      "filter":["in","class","minor","service","tertiary"],
      "paint":{"line-color":"#cfd6d4","line-opacity":0.68,"line-width":["interpolate",["linear"],["zoom"],12,0.6,16,2,19,9]}},
    {"id":"roads","type":"line","source":"osm","source-layer":"transportation","minzoom":8,
      "filter":["in","class","motorway","trunk","primary","secondary","motorway_link"],
      "paint":{"line-color":"#ffdd91","line-width":["interpolate",["linear"],["zoom"],8,0.7,12,1.4,16,4,19,14]}},
    {"id":"names","type":"symbol","source":"osm","source-layer":"transportation_name","minzoom":12,
      "layout":{"symbol-placement":"line","text-field":["coalesce",["get","name:vi"],["get","name"],""],"text-font":["Noto Sans Regular"],"text-size":12,"symbol-spacing":300,"text-padding":8},
      "paint":{"text-color":"#ffffff","text-halo-color":"#10151d","text-halo-width":1.8}}
  ]
}
""";

  private SatelliteStyle() {}
}
