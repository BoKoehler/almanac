package io.github.bokoehler.almanac.calendar;

/**
 * Decides when Almanac's calendar moves to the next day, from the overworld clock. Pure Java.
 *
 * <p>Rules (see "Review decisions" in docs/DESIGN.md):
 * <ul>
 *   <li>Each forward crossing of a day boundary on the overworld clock counts as exactly one day. That
 *   covers the normal day rollover, sleeping and {@code /time set day}, which all move the clock
 *   forward to the next morning.</li>
 *   <li>A jump of several days at once ({@code /time add 240000}) still counts as one day, so
 *   commands can't skip seasons by accident. {@code /almanac date} changes the calendar on purpose.</li>
 *   <li>Moving the clock backward ({@code /time set 0}) never changes the calendar.</li>
 * </ul>
 */
public final class DayCounter {
	public static final long TICKS_PER_DAY = 24_000L;

	private DayCounter() {
	}

	/** Which overworld day a clock reading falls on. */
	public static long clockDay(long clockTicks) {
		return Math.floorDiv(clockTicks, TICKS_PER_DAY);
	}

	/** Calendar days to add when the clock day moves from {@code previousClockDay} to {@code currentClockDay}. */
	public static int daysToAdvance(long previousClockDay, long currentClockDay) {
		return currentClockDay > previousClockDay ? 1 : 0;
	}

	/** How far through the current day the clock is, from 0 (day boundary) up to but not including 1. */
	public static double fractionOfDay(long clockTicks) {
		return Math.floorMod(clockTicks, TICKS_PER_DAY) / (double) TICKS_PER_DAY;
	}
}
