package io.github.bokoehler.almanac.climate;

/**
 * The daily temperature swing: coldest just before sunrise, warmest in mid-afternoon.
 *
 * <p>Times are fractions of the Minecraft day from sunrise: clock tick 0 is sunrise (06:00), 6000 is noon
 * and 18000 is midnight. The curve rises for about 9.5 hours and falls for the other 14.5. Changing day
 * length through the clock's rate keeps sunrise at tick 0, so this curve stays right all year.
 */
public final class DiurnalCycle {
	/** Clock tick 23,500 (05:30). */
	public static final double COLDEST = 23_500.0 / 24_000.0;
	/** Clock tick 9,000 (15:00). */
	public static final double WARMEST = 9_000.0 / 24_000.0;
	/** How much of the swing overcast skies remove (clouds keep days cooler and nights warmer). */
	public static final double CLOUD_DAMPING = 0.6;

	private static final double RISE = YearCycle.wrap(WARMEST - COLDEST);

	private DiurnalCycle() {
	}

	/** The shape of the day, from -1 (coldest, just before sunrise) to +1 (warmest, mid-afternoon). */
	public static double shape(double dayFraction) {
		double sinceColdest = YearCycle.wrap(dayFraction - COLDEST);
		if (sinceColdest < RISE) {
			return -StrictMath.cos(StrictMath.PI * sinceColdest / RISE);
		}
		return StrictMath.cos(StrictMath.PI * (sinceColdest - RISE) / (1.0 - RISE));
	}

	/**
	 * How far above (+) or below (-) the daily mean the temperature is at this time of day.
	 *
	 * @param diurnalRange difference between the warmest and coldest hour on a clear day, in °C
	 * @param cloudiness   0 for clear skies to 1 for full overcast or rain
	 * @param dayLength    from {@link Daylight#dayLength}: the swing shrinks under polar night and midnight sun
	 */
	public static double offset(double dayFraction, double diurnalRange, double cloudiness, double dayLength) {
		double clouds = 1.0 - CLOUD_DAMPING * Math.clamp(cloudiness, 0.0, 1.0);
		double sun = 0.3 + 0.7 * StrictMath.sin(StrictMath.PI * Math.clamp(dayLength, 0.0, 1.0));
		return shape(dayFraction) * diurnalRange * 0.5 * clouds * sun;
	}
}
