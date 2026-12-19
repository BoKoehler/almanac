package io.github.bokoehler.almanac.calendar;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CalendarDateTest {
	@Test
	void dayZeroIsTheFirstDayOfSpringInYearOne() {
		CalendarDate date = new CalendarDate(0, 28);
		assertEquals(1, date.year());
		assertEquals(Season.SPRING, date.season());
		assertEquals(SubSeason.EARLY, date.subSeason());
		assertEquals(1, date.dayOfSeason());
		assertEquals(1, date.dayOfYear());
		assertTrue(date.isFirstDayOfSeason());
	}

	@Test
	void seasonsAndYearsRollOver() {
		assertEquals(Season.SPRING, new CalendarDate(27, 28).season());
		assertEquals(28, new CalendarDate(27, 28).dayOfSeason());
		assertEquals(Season.SUMMER, new CalendarDate(28, 28).season());
		assertEquals(Season.WINTER, new CalendarDate(111, 28).season());
		assertEquals(112, new CalendarDate(111, 28).dayOfYear());

		CalendarDate nextYear = new CalendarDate(112, 28);
		assertEquals(2, nextYear.year());
		assertEquals(Season.SPRING, nextYear.season());
		assertEquals(1, nextYear.dayOfYear());
	}

	@Test
	void subSeasonsSplitEachSeasonInThirds() {
		// 28 days: early 1-10, mid 11-19, late 20-28
		assertEquals(SubSeason.EARLY, CalendarDate.of(1, Season.AUTUMN, 10, 28).subSeason());
		assertEquals(SubSeason.MID, CalendarDate.of(1, Season.AUTUMN, 11, 28).subSeason());
		assertEquals(SubSeason.MID, CalendarDate.of(1, Season.AUTUMN, 19, 28).subSeason());
		assertEquals(SubSeason.LATE, CalendarDate.of(1, Season.AUTUMN, 20, 28).subSeason());
		assertEquals(SubSeason.LATE, CalendarDate.of(1, Season.AUTUMN, 28, 28).subSeason());

		// Shortest allowed season: one day each
		assertEquals(SubSeason.EARLY, CalendarDate.of(1, Season.SPRING, 1, 3).subSeason());
		assertEquals(SubSeason.MID, CalendarDate.of(1, Season.SPRING, 2, 3).subSeason());
		assertEquals(SubSeason.LATE, CalendarDate.of(1, Season.SPRING, 3, 3).subSeason());
	}

	@ParameterizedTest
	@ValueSource(ints = {3, 7, 24, 28, 32, 120})
	void ofRoundTripsEveryDayOfTheYear(int daysPerSeason) {
		for (long day = 0; day < daysPerSeason * 4L * 2; day++) {
			CalendarDate date = new CalendarDate(day, daysPerSeason);
			CalendarDate rebuilt = CalendarDate.of(date.year(), date.season(), date.dayOfSeason(), daysPerSeason);
			assertEquals(date, rebuilt);
		}
	}

	@Test
	void changingSeasonLengthKeepsYearSeasonAndProgress() {
		CalendarDate midSummer = CalendarDate.of(3, Season.SUMMER, 15, 28);
		CalendarDate longer = midSummer.withDaysPerSeason(56);
		assertEquals(3, longer.year());
		assertEquals(Season.SUMMER, longer.season());
		assertEquals(29, longer.dayOfSeason());

		CalendarDate shorter = CalendarDate.of(1, Season.WINTER, 28, 28).withDaysPerSeason(7);
		assertEquals(Season.WINTER, shorter.season());
		assertEquals(7, shorter.dayOfSeason());

		CalendarDate first = CalendarDate.of(2, Season.AUTUMN, 1, 28).withDaysPerSeason(5);
		assertEquals(1, first.dayOfSeason());
	}

	@Test
	void yearProgressStaysWithinZeroAndOne() {
		assertEquals(0.0, new CalendarDate(0, 28).yearProgress(0.0));
		assertEquals(0.5, CalendarDate.of(1, Season.AUTUMN, 1, 28).yearProgress(0.0), 1e-12);
		assertTrue(new CalendarDate(111, 28).yearProgress(1.0) < 1.0);
	}

	@Test
	void plusDaysNeverGoesNegative() {
		assertEquals(0, new CalendarDate(5, 28).plusDays(-10).day());
		assertEquals(15, new CalendarDate(5, 28).plusDays(10).day());
	}

	@Test
	void rejectsInvalidValues() {
		assertThrows(IllegalArgumentException.class, () -> new CalendarDate(-1, 28));
		assertThrows(IllegalArgumentException.class, () -> new CalendarDate(0, 2));
		assertThrows(IllegalArgumentException.class, () -> new CalendarDate(0, 121));
		assertThrows(IllegalArgumentException.class, () -> CalendarDate.of(0, Season.SPRING, 1, 28));
		assertThrows(IllegalArgumentException.class, () -> CalendarDate.of(1, Season.SPRING, 29, 28));
	}
}
