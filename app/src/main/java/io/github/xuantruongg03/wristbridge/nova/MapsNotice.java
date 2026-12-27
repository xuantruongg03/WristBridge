package io.github.xuantruongg03.wristbridge.nova;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.*;
import org.json.*;

/** A short-lived turn card. No location or geometry is inferred from notification text. */
final class MapsNotice {
  static final String PACKAGE = "com.google.android.apps.maps";
  static final Pattern DIST =
      Pattern.compile("(?i)(?<![0-9])([0-9]{1,4}(?:[,.][0-9]{1,2})?)[ ]*(km|m|ft|mi)\\b(?!/)");
  final String title, body, eta, direction;
  final boolean near;

  MapsNotice(String a, String b, String c, String d, boolean n) {
    title = a;
    body = b;
    eta = c;
    direction = d;
    near = n;
  }

  private static String trim(String s, int n) {
    if (s == null) return "";
    s = s.replaceAll("[\\s\\u00a0\\u202f]+", " ").trim();
    return s.substring(0, Math.min(s.length(), n));
  }

  static MapsNotice parse(String title, String body, String eta) {
    String a = trim(title, 96), b = trim(body, 100), c = trim(eta, 45);
    String words =
        Normalizer.normalize((a + " " + b).toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
            .replaceAll("\\p{M}+", "")
            .replace('đ', 'd');
    String d = "";
    if (words.matches(".*(quay dau|u.turn).*")) d = "uturn";
    else if (words.matches(".*(vong xuyen|bung binh|roundabout).*")) d = "roundabout";
    else if (words.matches(".*(da den dich|you.ve arrived|arrive at your destination).*"))
      d = "finish";
    else if (words.matches(
        ".*(re|queo|chech|giu|turn|bear|keep|slight|exit|ngoat).{0,24}\\b(trai|left)\\b.*"))
      d = words.contains("chech") || words.contains("slight") ? "slight-left" : "left";
    else if (words.matches(
        ".*(re|queo|chech|giu|turn|bear|keep|slight|exit|ngoat).{0,24}\\b(phai|right)\\b.*"))
      d = words.contains("chech") || words.contains("slight") ? "slight-right" : "right";
    else if (words.matches(".*(di thang|tiep tuc|continue|straight).*")) d = "straight";
    Matcher m = DIST.matcher(a + " " + b);
    if (!m.find()) {
      if (d.isEmpty()) return null;
      return new MapsNotice(
          trim(a.isEmpty() ? b : a, 30), a.isEmpty() ? "" : trim(b, 88), c, d, false);
    }
    String unit = m.group(2).toLowerCase(Locale.ROOT);
    double meters =
        Double.parseDouble(m.group(1).replace(',', '.'))
            * switch (unit) {
              case "km" -> 1000;
              case "ft" -> .3048;
              case "mi" -> 1609.34;
              default -> 1;
            };
    String distance = m.group(0);
    String line = m.replaceFirst("").replaceFirst("(?i)^\\s*(in |sau )?[-–• ·:]*", "").trim();
    if (d.isEmpty() && line.isEmpty() && c.isEmpty()) return null;
    return new MapsNotice(
        distance,
        trim(line, 88),
        c,
        d,
        meters <= 150 && !d.isEmpty() && !d.equals("straight") && !d.equals("finish"));
  }

  String encode(long seq, boolean pulse) {
    try {
      return new JSONObject()
          .put("v", 1)
          .put("seq", seq)
          .put("source", "maps")
          .put("turn", title)
          .put("body", body)
          .put("eta", eta)
          .put("dir", direction)
          .put("byDir", 1)
          .put("pulse", near && pulse ? 1 : 0)
          .toString();
    } catch (JSONException e) {
      throw new IllegalStateException(e);
    }
  }
}
