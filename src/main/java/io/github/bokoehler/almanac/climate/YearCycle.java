package io.github.bokoehler.almanac.climate;

/**
 * Where the fixed points of the year fall, as fractions of the year (0 is the first day of spring).
 *
 * <p>Each season is a quarter of the year and splits into early, mid and late thirds. The solstices fall
 * at the start of mid summer and mid winter, so the first day of spring still has short days and late
 * spring already has long ones, as in the real meteorological calendar.
 */
public final class YearCycle {
	public static final double TAU = 2.0 * StrictMath.PI;

	/** Longest day (northern hemisphere): the start of mid summer. */
	public static final double SUMMER_SOLSTICE = 1.0 / 3.0;
	/** Shortest day (northern hemisphere): the start of mid winter. */
	public static final double WINTER_SOLSTICE = 5.0 / 6.0;

	private YearCycle() {
	}

	/** Wraps any fraction into 0 (inclusive) to 1 (exclusive). */
	public static double wrap(double fraction) {
		double wrapped = fraction - StrictMath.floor(fraction);
		return wrapped >= 1.0 ? 0.0 : wrapped;
	}

	/** The same moment of the year on the other side of the equator, half a year apart. */
	public static double otherHemisphere(double yearFraction) {
		return wrap(yearFraction + 0.5);
	}
}
