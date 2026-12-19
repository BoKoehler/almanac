package io.github.bokoehler.almanac.debug;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FastForwardSpeedTest {
	@Test
	void secondsPerDayBecomeAClockRateWithinVanillasLimit() {
		assertEquals(600.0F, FastForwardSpeed.rate(2.0));
		assertEquals(1000.0F, FastForwardSpeed.rate(1.2));
		assertEquals(1000.0F, FastForwardSpeed.rate(0.1), "never faster than /time rate allows");
		assertEquals(20.0F, FastForwardSpeed.rate(60.0));
		assertEquals(20.0F, FastForwardSpeed.rate(600.0));
	}

	@Test
	void theLastStepLandsExactlyOnTheTarget() {
		assertEquals(600.0F, FastForwardSpeed.stepRate(5_000, 600.0F));
		assertEquals(600.0F, FastForwardSpeed.stepRate(600, 600.0F));
		assertEquals(250.0F, FastForwardSpeed.stepRate(250, 600.0F));
		assertEquals(0.0F, FastForwardSpeed.stepRate(-3, 600.0F));
	}

	@Test
	void daysDoneCountsWholeDays() {
		assertEquals(0, FastForwardSpeed.daysDone(3, 3 * 24_000));
		assertEquals(0, FastForwardSpeed.daysDone(3, 3 * 24_000 - 1));
		assertEquals(1, FastForwardSpeed.daysDone(3, 2 * 24_000));
		assertEquals(3, FastForwardSpeed.daysDone(3, 0));
	}

	@Test
	void clockTimeStartsAtSunrise() {
		assertEquals("06:00", ClimateReport.clockTime(0));
		assertEquals("12:00", ClimateReport.clockTime(6_000));
		assertEquals("00:00", ClimateReport.clockTime(18_000));
		assertEquals("05:59", ClimateReport.clockTime(23_999));
		assertEquals("06:30", ClimateReport.clockTime(24_500));
	}
}
