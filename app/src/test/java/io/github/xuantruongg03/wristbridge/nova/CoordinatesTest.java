package io.github.xuantruongg03.wristbridge.nova;

import java.util.Objects;

public class CoordinatesTest {
  private static int count;

  static void expect(String input, String expected) {
    String actual = Coordinates.parse(input);
    if (!Objects.equals(expected, actual)) throw new AssertionError(input + " -> " + actual);
    count++;
  }

  @org.junit.Test
  public void parseCoordinates() {
    expect(null, null);
    expect(" 21.02850, 105.85420 ", "21.0285,105.8542");
    expect("Hà Nội\n21.02,105.84", "21.02,105.84");
    expect("90,-180", "90,-180");
    expect("-90,180", "-90,180");
    expect("90.000000000000001,100", null);
    expect("-91,15", null);
    expect("9,-180.1", null);
    expect("geo:0,0?q=Hanoi", null);
    expect("geo:0,0?q=10.2,106.1(Office)", "10.2,106.1");
    expect("https://maps.google.com/?q=20%2C%20100&z=11", "20,100");
    expect("https://www.google.com/maps/dir/?api=1&destination=-2.4%2c6.04", "-2.4,6.04");
    expect("geo:-1.2,2.5", "-1.2,2.5");
    expect("https://maps.app.goo.gl/example", null);
    expect("https://maps.google.com/?q=10,2011", null);
    expect("0,0;intent://anything", null);
    expect("0".repeat(4097), null);
    expect("NaN,80", null);
    System.out.println(count + " tests passed");
  }
}
