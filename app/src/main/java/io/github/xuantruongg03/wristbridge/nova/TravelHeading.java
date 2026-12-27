package io.github.xuantruongg03.wristbridge.nova;

/** Course over ground, clockwise from true north. Does not use the phone's orientation. */
final class TravelHeading {
  private Route.Point anchor;
  private double error, degrees = Double.NaN;
  private long last = -1;

  double update(Route.Point fix, long time, double accuracy, double speed, double bearing) {
    if (last >= 0 && time - last > WatchPlan.MAX_AGE) reset();
    last = time;
    if (accuracy > 25) return value();

    double sample = Double.NaN;
    // Hold orientation at a traffic light. An absent speed is represented by NaN.
    boolean stopped = speed < 0.75;
    if (speed >= 1.3 && Double.isFinite(bearing)) {
      sample = bearing;
    } else if (!stopped
        && anchor != null
        && anchor.distance(fix) >= Math.max(10, error + accuracy)) {
      double east =
          Math.IEEEremainder(fix.lon - anchor.lon, 360)
              * Math.cos(Math.toRadians((fix.lat + anchor.lat) / 2));
      sample = Math.toDegrees(Math.atan2(east, fix.lat - anchor.lat));
    }
    if (anchor == null || stopped || Double.isFinite(sample)) {
      anchor = fix;
      error = accuracy;
    }
    if (Double.isFinite(sample)) {
      double delta = Math.IEEEremainder(sample - degrees, 360);
      // Smooth small variations across north, but follow a real turn immediately.
      if (!Double.isFinite(degrees) || Math.abs(delta) >= 35) degrees = sample;
      else if (Math.abs(delta) > 3) degrees += 0.55 * delta;
      degrees = (degrees + 360) % 360;
    }
    return value();
  }

  boolean hasCourse() {
    return Double.isFinite(degrees);
  }

  private double value() {
    return Double.isFinite(degrees) ? degrees : 0;
  }

  void reset() {
    last = -1;
    anchor = null;
    degrees = Double.NaN;
  }
}
