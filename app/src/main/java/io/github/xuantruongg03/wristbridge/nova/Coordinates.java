package io.github.xuantruongg03.wristbridge.nova;

import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parse explicit coordinates locally. Never fetch or launch an untrusted shared URL. */
public final class Coordinates {
  private Coordinates() {}

  private static final String NUMBER = "([+-]?[0-9]{1,3}(?:[.][0-9]{1,15})?)";
  private static final String PAIR = NUMBER + "[ \\t]*,[ \\t]*" + NUMBER;
  private static final Pattern LINE = Pattern.compile("(?m)^[ \\t]*" + PAIR + "[ \\t]*$");
  private static final Pattern QUERY =
      Pattern.compile("(?i)[?&](?:destination|q|query|ll)=" + PAIR + "(?=$|[&#(\\s])");
  private static final Pattern GEO = Pattern.compile("(?i)^geo:" + PAIR + "(?=$|[?;])");

  public static String parse(String input) {
    if (input == null || input.length() > 4096) return null;
    String s = input.trim().replace("%2C", ",").replace("%2c", ",").replace("%20", " ");
    Matcher m = QUERY.matcher(s);
    if (!m.find()) {
      // geo:0,0?q=address is a text search, not a point in the Gulf of Guinea.
      if (s.contains("?")) return null;
      m = GEO.matcher(s);
      if (!m.find()) {
        m = LINE.matcher(s);
        if (!m.find()) return null;
      }
    }
    BigDecimal lat = new BigDecimal(m.group(1));
    BigDecimal lon = new BigDecimal(m.group(2));
    if (lat.abs().compareTo(BigDecimal.valueOf(90)) > 0
        || lon.abs().compareTo(BigDecimal.valueOf(180)) > 0) return null;
    return lat.stripTrailingZeros().toPlainString()
        + ","
        + lon.stripTrailingZeros().toPlainString();
  }
}
