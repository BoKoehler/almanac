package io.github.bokoehler.almanac.calendar;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class YearClockPositionTest {
	private static final long DAY = DayCounter.TICKS_PER_DAY;
	private static final long YEAR = YearClockPosition.TICKS_PER_YEAR;

	@Test
	void standardYearIsFourTwentyEightDaySeasons() {
		assertEquals(2_688_000L, YEAR);
		assertEquals(1.0, YearClockPosition.scale(112), 0.0);
	}

	@Test
	void defaultSeasonsRunTheClockAtGameSpeed() {
		assertEquals(0, YearClockPosition.target(0, 0, 112));
		assertEquals(5 * DAY + 6_000, YearClockPosition.target(5, 6_000, 112));
		// Year 2 starts exactly one standard year on.
		assertEquals(YEAR, YearClockPosition.target(112, 0, 112));
		assertEquals(1.0f, YearClockPosition.rate(1.0f, 112), 0.0f);
	}

	@Test
	void otherSeasonLengthsScaleToTheStandardYear() {
		// 56-day seasons: day 112 is the middle of the year, and the clock runs at half speed.
		assertEquals(YEAR / 2, YearClockPosition.target(112, 0, 224));
		assertEquals(0.5f, YearClockPosition.rate(1.0f, 224), 1e-7f);
		// 3-day seasons make a 12-day year, so day 6 is halfway too.
		assertEquals(YEAR / 2, YearClockPosition.target(6, 0, 12));
		assertEquals(112.0f / 12.0f, YearClockPosition.rate(1.0f, 12), 1e-5f);
		// The same season and progress lands on the same tick whatever the season length.
		CalendarDate midSummer28 = CalendarDate.of(1, Season.SUMMER, 15, 28);
		CalendarDate midSummer90 = CalendarDate.of(1, Season.SUMMER, 46, 90);
		double progress28 = YearClockPosition.yearProgress(YearClockPosition.target(midSummer28.day(), 0, 112));
		double progress90 = YearClockPosition.yearProgress(YearClockPosition.target(midSummer90.day(), 0, 360));
		assertEquals(progress28, progress90, 0.005);
	}

	@Test
	void theClockKeepsPaceAcrossADayBoundary() {
		int daysPerYear = 4 * 40;
		long endOfDay = YearClockPosition.target(10, DAY - 1, daysPerYear);
		long nextMorning = YearClockPosition.target(11, 0, daysPerYear);
		double step = YearClockPosition.scale(daysPerYear);
		assertTrue(nextMorning - endOfDay <= Math.ceil(step) + 1, "no jump at the day boundary");
		assertFalse(YearClockPosition.needsReset(endOfDay + Math.round(step), nextMorning, YearClockPosition.rate(1.0f, daysPerYear)));
	}

	@Test
	void yearProgressMatchesTheCalendar() {
		for (int daysPerSeason : new int[] {3, 28, 45, 120}) {
			CalendarDate date = CalendarDate.of(3, Season.AUTUMN, 2, daysPerSeason);
			long clock = YearClockPosition.target(date.day(), 6_000, date.daysPerYear());
			assertEquals(date.yearProgress(0.25), YearClockPosition.yearProgress(clock), 1e-6, "season length " + daysPerSeason);
		}
	}

	@Test
	void aFrozenDateHoldsTheMiddleOfTheDay() {
		assertEquals(YearClockPosition.target(30, 12_000, 112), YearClockPosition.frozenTarget(30, 112));
	}

	@Test
	void smallDriftIsLeftAloneButJumpsAreReset() {
		assertFalse(YearClockPosition.needsReset(1_000, 1_002, 1.0f));
		assertTrue(YearClockPosition.needsReset(1_000, 1_000 + DAY, 1.0f), "sleeping or /time add");
		// At fast-forward speed both clocks move hundreds of ticks per tick, so allow more.
		assertFalse(YearClockPosition.needsReset(1_000, 2_000, 1_000.0f));
		assertTrue(YearClockPosition.needsReset(1_000, 1_000 + 30 * DAY, 1_000.0f));
	}

	@Test
	void onlyRealRateChangesAreSent() {
		assertFalse(YearClockPosition.rateDiffers(1.0f, 1.0f));
		assertFalse(YearClockPosition.rateDiffers(933.3333f, 933.33325f));
		assertTrue(YearClockPosition.rateDiffers(1.0f, 0.5f));
		assertTrue(YearClockPosition.rateDiffers(1.0f, 1_000.0f));
	}
}
