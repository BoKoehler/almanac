package io.github.bokoehler.almanac.climate;

/**
 * The yearly temperature swing around a place's mean, with seasonal lag.
 *
 * <p>Sunlight peaks at the summer solstice, but land and water take weeks to warm up, so the warmest
 * time comes {@code lag} later (the coldest likewise after the winter solstice). Coasts have a long lag
 * and a small swing; deserts and continents have a short lag and a big swing.
 */
public final class SeasonalCurve {
	private SeasonalCurve() {
	}

	/**
	 * How far above (+) or below (-) the yearly mean the daily mean temperature is.
	 *
	 * @param yearFraction the moment of the year in the place's own hemisphere, 0 to 1
	 * @param amplitude    half the difference between the warmest and coldest daily means, in °C
	 * @param lag          how long after the solstice the warmest day comes, as a fraction of the year
	 */
	public static double anomaly(double yearFraction, double amplitude, double lag) {
		return amplitude * StrictMath.cos(YearCycle.TAU * (yearFraction - warmestPoint(lag)));
	}

	/** The fraction of the year with the warmest daily mean. The coldest is half a year later. */
	public static double warmestPoint(double lag) {
		return YearCycle.wrap(YearCycle.SUMMER_SOLSTICE + lag);
	}
}
