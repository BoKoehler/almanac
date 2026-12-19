package io.github.bokoehler.almanac.climate;

/**
 * Day length from the sun's real geometry: the sunrise equation for a 23.44° axial tilt.
 *
 * <p>At 45° latitude days run from about 8.6 to 15.4 hours. Near the equator they stay close to 12 hours
 * all year. Beyond the polar circles (66.56°) there is midnight sun in summer and polar night in winter.
 * Negative latitudes are the southern hemisphere, with the seasons reversed.
 */
public final class Daylight {
	public static final double AXIAL_TILT_DEGREES = 23.44;

	private Daylight() {
	}

	/** The sun's declination in degrees: +23.44 at the summer solstice, -23.44 at the winter one. */
	public static double declination(double yearFraction) {
		return AXIAL_TILT_DEGREES * StrictMath.cos(YearCycle.TAU * (yearFraction - YearCycle.SUMMER_SOLSTICE));
	}

	/**
	 * How much of the day the sun is up, from 0 (polar night) to 1 (midnight sun).
	 *
	 * @param latitude     degrees, -90 to 90
	 * @param yearFraction the moment of the year (global, not hemisphere-adjusted), 0 to 1
	 */
	public static double dayLength(double latitude, double yearFraction) {
		double phi = StrictMath.toRadians(Math.clamp(latitude, -89.9, 89.9));
		double delta = StrictMath.toRadians(declination(yearFraction));
		double cosHourAngle = -StrictMath.tan(phi) * StrictMath.tan(delta);
		if (cosHourAngle >= 1.0) {
			return 0.0;
		}
		if (cosHourAngle <= -1.0) {
			return 1.0;
		}
		return StrictMath.acos(cosHourAngle) / StrictMath.PI;
	}
}
