package io.github.bokoehler.almanac.calendar;

/**
 * Where Almanac's year clock ({@code almanac:year}) should stand, and how fast it should run. Pure Java.
 *
 * <p>The year clock always counts a <b>standard year</b> of 4 × 28 days ({@value #TICKS_PER_YEAR} ticks),
 * whatever the configured season length, so year timelines are written once: with the default 28-day
 * seasons one clock tick is one game tick, with 56-day seasons the clock runs at half speed. Its
 * position is the calendar's date plus the overworld's time of day, scaled to the standard year, so
 * a timeline keyframe at tick {@code d × 24,000} is the start of day {@code d + 1} of a standard year.
 */
public final class YearClockPosition {
	public static final int STANDARD_DAYS_PER_YEAR = CalendarDate.SEASONS_PER_YEAR * CalendarDate.DEFAULT_DAYS_PER_SEASON;
	public static final long TICKS_PER_YEAR = STANDARD_DAYS_PER_YEAR * DayCounter.TICKS_PER_DAY;

	/** Where a frozen date ({@code calendar.advance_seasons} off) holds the clock: the middle of the day. */
	static final long FROZEN_TICKS_INTO_DAY = DayCounter.TICKS_PER_DAY / 2;

	private YearClockPosition() {
	}

	/** Year-clock ticks per overworld-clock tick. */
	public static double scale(int daysPerYear) {
		return (double) STANDARD_DAYS_PER_YEAR / daysPerYear;
	}

	/**
	 * The year-clock reading for a moment.
	 *
	 * @param day          the calendar's day count from the start of year 1 ({@link CalendarDate#day()})
	 * @param ticksIntoDay how far through the day the overworld clock is, 0 to 23,999
	 * @param daysPerYear  the calendar's days per year
	 */
	public static long target(long day, long ticksIntoDay, int daysPerYear) {
		long years = Math.floorDiv(day, daysPerYear);
		long dayOfYear = Math.floorMod(day, daysPerYear);
		double withinYear = (dayOfYear * (double) DayCounter.TICKS_PER_DAY + ticksIntoDay) * scale(daysPerYear);
		return years * TICKS_PER_YEAR + (long) Math.floor(withinYear);
	}

	/** The reading that holds a frozen date: the middle of that day. */
	public static long frozenTarget(long day, int daysPerYear) {
		return target(day, FROZEN_TICKS_INTO_DAY, daysPerYear);
	}

	/** How fast the year clock runs so that it keeps pace with the overworld clock. */
	public static float rate(float overworldRate, int daysPerYear) {
		return (float) (overworldRate * scale(daysPerYear));
	}

	/** True if a rate differs enough from the clock's current one to be worth sending to every player. */
	public static boolean rateDiffers(float current, float wanted) {
		return Math.abs(current - wanted) > 1.0e-6f * Math.max(1.0f, Math.abs(wanted));
	}

	/**
	 * How far the clock may drift from its target before it is reset. Both clocks round their fractional
	 * ticks on their own, so they can be a tick or two apart, a few more at a high rate; every reset is
	 * sent to every player, so small differences are left alone.
	 */
	public static long tolerance(float yearRate) {
		return 2 + (long) Math.ceil(2.0 * Math.abs(yearRate));
	}

	/** True if the clock reading {@code current} is far enough from {@code target} to reset it. */
	public static boolean needsReset(long current, long target, float yearRate) {
		return Math.abs(current - target) > tolerance(yearRate);
	}

	/** How far through the standard year a clock reading is, 0 up to but not including 1. */
	public static double yearProgress(long clockTicks) {
		return Math.floorMod(clockTicks, TICKS_PER_YEAR) / (double) TICKS_PER_YEAR;
	}
}
