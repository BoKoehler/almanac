package io.github.bokoehler.almanac.calendar;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DayCounterTest {
	private static final long DAY = DayCounter.TICKS_PER_DAY;

	@Test
	void clockDayCountsWholeDays() {
		assertEquals(0, DayCounter.clockDay(0));
		assertEquals(0, DayCounter.clockDay(DAY - 1));
		assertEquals(1, DayCounter.clockDay(DAY));
		assertEquals(10, DayCounter.clockDay(10 * DAY + 13_000));
	}

	@Test
	void normalRolloverAndSleepAddOneDay() {
		// Natural rollover: the clock ticks past midnight into the next day.
		assertEquals(1, DayCounter.daysToAdvance(DayCounter.clockDay(DAY - 1), DayCounter.clockDay(DAY)));
		// Sleeping or /time set day: the clock jumps forward to the next morning.
		assertEquals(1, DayCounter.daysToAdvance(DayCounter.clockDay(5 * DAY + 18_000), DayCounter.clockDay(6 * DAY)));
	}

	@Test
	void bigForwardJumpsCountAsOneDay() {
		assertEquals(1, DayCounter.daysToAdvance(3, 13));
	}

	@Test
	void backwardJumpsAndSameDayChangeNothing() {
		// /time set 0 from day 40
		assertEquals(0, DayCounter.daysToAdvance(40, 0));
		assertEquals(0, DayCounter.daysToAdvance(7, 7));
	}

	@Test
	void fractionOfDay() {
		assertEquals(0.0, DayCounter.fractionOfDay(3 * DAY));
		assertEquals(0.25, DayCounter.fractionOfDay(3 * DAY + 6_000));
	}
}
