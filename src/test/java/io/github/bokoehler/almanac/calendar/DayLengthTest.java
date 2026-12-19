package io.github.bokoehler.almanac.calendar;

import io.github.bokoehler.almanac.climate.YearCycle;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DayLengthTest {
	private static final double HALF = DayLength.NIGHT_START;

	@Test
	void solsticesFollowFortyFiveDegrees() {
		assertEquals(15.4, DayLength.hours(DayLength.daylight(YearCycle.SUMMER_SOLSTICE, 1.0)), 0.1);
		assertEquals(8.6, DayLength.hours(DayLength.daylight(YearCycle.WINTER_SOLSTICE, 1.0)), 0.1);
	}

	@Test
	void equinoxesAndStrengthZeroAreVanilla() {
		double springEquinox = (YearCycle.SUMMER_SOLSTICE + YearCycle.WINTER_SOLSTICE - 1.0) / 2.0;
		assertEquals(0.5, DayLength.daylight(springEquinox, 1.0), 1e-9);
		for (double year = 0.0; year < 1.0; year += 0.05) {
			double daylight = DayLength.daylight(year, 0.0);
			assertEquals(0.5, daylight, 0.0);
			assertEquals(1.0, DayLength.rateFactor(daylight, true), 0.0);
			assertEquals(1.0, DayLength.rateFactor(daylight, false), 0.0);
		}
	}

	@Test
	void summerDaysRunSlowAndNightsFast() {
		double summer = DayLength.daylight(YearCycle.SUMMER_SOLSTICE, 1.0);
		assertTrue(DayLength.rateFactor(summer, true) < 0.8);
		assertTrue(DayLength.rateFactor(summer, false) > 1.35);
		double winter = DayLength.daylight(YearCycle.WINTER_SOLSTICE, 1.0);
		assertTrue(DayLength.rateFactor(winter, true) > 1.35);
		assertTrue(DayLength.rateFactor(winter, false) < 0.8);
	}

	@Test
	void everyDayStillTakesTwentyFourThousandGameTicks() {
		for (double strength : new double[] {0.0, 0.5, 1.0, DayLength.MAX_STRENGTH}) {
			for (double year = 0.0; year < 1.0; year += 0.01) {
				double daylight = DayLength.daylight(year, strength);
				double gameTicks = HALF / DayLength.rateFactor(daylight, true) + HALF / DayLength.rateFactor(daylight, false);
				assertEquals(24_000.0, gameTicks, 1e-6, "strength " + strength + ", year " + year);
				// And the day half really lasts the daylight share of them.
				assertEquals(daylight * 24_000.0, HALF / DayLength.rateFactor(daylight, true), 1e-6);
			}
		}
	}

	@Test
	void strongSettingsAreCapped() {
		for (double year = 0.0; year < 1.0; year += 0.01) {
			double daylight = DayLength.daylight(year, DayLength.MAX_STRENGTH);
			assertTrue(daylight >= DayLength.MIN_DAYLIGHT && daylight <= 1.0 - DayLength.MIN_DAYLIGHT);
			assertTrue(DayLength.rateFactor(daylight, true) <= 2.5 && DayLength.rateFactor(daylight, false) <= 2.5);
		}
	}

	@Test
	void theDayHalfIsSunriseToSixInTheEvening() {
		assertTrue(DayLength.isDayHalf(0));
		assertTrue(DayLength.isDayHalf(11_999));
		assertFalse(DayLength.isDayHalf(12_000));
		assertFalse(DayLength.isDayHalf(23_999));
		assertTrue(DayLength.isDayHalf(5 * 24_000L + 6_000));
	}

	@Test
	void aCalendarDateUsesItsMiddayForBothHalves() {
		CalendarDate midSummer = CalendarDate.of(1, Season.SUMMER, 9, 28);
		assertEquals(DayLength.daylight(midSummer.yearProgress(0.5), 1.0), DayLength.daylight(midSummer, 1.0), 0.0);
		assertTrue(DayLength.daylight(midSummer, 1.0) > 0.6);
	}
}
