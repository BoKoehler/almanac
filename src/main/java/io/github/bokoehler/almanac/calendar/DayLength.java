package io.github.bokoehler.almanac.calendar;

import io.github.bokoehler.almanac.climate.ClimateZone;
import io.github.bokoehler.almanac.climate.Daylight;

/**
 * Seasonal day length through the overworld clock's rate. Pure Java.
 *
 * <p>The day keeps its 24,000 clock ticks (review decision #10); only how fast the clock runs changes.
 * The day half (clock ticks 0–11,999: sunrise at 06:00 to 18:00, all of vanilla's full daylight) runs
 * slower in summer and faster in winter, and the night half (12,000–23,999, which holds both twilights)
 * the other way round, so a whole day still takes 24,000 game ticks: crops, furnaces and phantoms see no
 * change. At the equinoxes both halves run at normal speed, exactly as in vanilla.
 *
 * <p>The overworld clock is global, so its day length follows one reference latitude, the temperate
 * zone's 45°: about 8.6 hours of daylight at midwinter and 15.4 at midsummer, scaled by a strength
 * setting (0 vanilla, 1 that latitude).
 */
public final class DayLength {
	/** Clock ticks into the day where the day half ends and the night half begins. */
	public static final long NIGHT_START = DayCounter.TICKS_PER_DAY / 2;
	/** The latitude whose day length the world follows. */
	public static final double REFERENCE_LATITUDE = ClimateZone.TEMPERATE.latitude();
	public static final double DEFAULT_STRENGTH = 1.0;
	public static final double MAX_STRENGTH = 1.5;
	/** Daylight never goes below this share of the day or above one minus it, so neither half races. */
	static final double MIN_DAYLIGHT = 0.2;

	private DayLength() {
	}

	/**
	 * The share of the day that is daylight, 0.5 at the equinoxes.
	 *
	 * @param yearFraction how far through the year, 0 to 1 ({@link CalendarDate#yearProgress})
	 * @param strength     0 for vanilla's even split, 1 for the reference latitude, up to {@link #MAX_STRENGTH}
	 */
	public static double daylight(double yearFraction, double strength) {
		double real = Daylight.dayLength(REFERENCE_LATITUDE, yearFraction);
		return Math.clamp(0.5 + strength * (real - 0.5), MIN_DAYLIGHT, 1.0 - MIN_DAYLIGHT);
	}

	/** The daylight share for a calendar date (the same for both halves of its day). */
	public static double daylight(CalendarDate date, double strength) {
		return daylight(date.yearProgress(0.5), strength);
	}

	/** True during the day half of the clock day. */
	public static boolean isDayHalf(long clockTicks) {
		return Math.floorMod(clockTicks, DayCounter.TICKS_PER_DAY) < NIGHT_START;
	}

	/**
	 * How much faster than normal the clock should run: below 1 stretches that half of the day, above 1
	 * shortens it. The day half lasts {@code 12,000 / factor} game ticks, and the two halves always add
	 * up to 24,000.
	 */
	public static double rateFactor(double daylight, boolean dayHalf) {
		return dayHalf ? 0.5 / daylight : 0.5 / (1.0 - daylight);
	}

	/** {@link #rateFactor(double, boolean)} for a clock reading. */
	public static double rateFactor(double daylight, long clockTicks) {
		return rateFactor(daylight, isDayHalf(clockTicks));
	}

	/** Hours of daylight in a 24-hour day for a daylight share. */
	public static double hours(double daylight) {
		return daylight * 24.0;
	}
}
