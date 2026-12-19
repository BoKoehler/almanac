package io.github.bokoehler.almanac.climate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DaylightTest {
	private static final double HOUR = 1.0 / 24.0;
	private static final double SPRING_EQUINOX = (YearCycle.SUMMER_SOLSTICE + YearCycle.WINTER_SOLSTICE - 1.0) / 2.0;

	@Test
	void midLatitudesMatchTheRealWorld() {
		// 45° north: about 15.4 hours at midsummer, 8.6 at midwinter, 12 at the equinox.
		assertEquals(15.4 * HOUR, Daylight.dayLength(45, YearCycle.SUMMER_SOLSTICE), 0.1 * HOUR);
		assertEquals(8.6 * HOUR, Daylight.dayLength(45, YearCycle.WINTER_SOLSTICE), 0.1 * HOUR);
		assertEquals(0.5, Daylight.dayLength(45, SPRING_EQUINOX), 0.01);
	}

	@Test
	void theEquatorStaysNearTwelveHours() {
		for (int i = 0; i < 100; i++) {
			assertEquals(0.5, Daylight.dayLength(0, i / 100.0), 1e-9);
		}
	}

	@Test
	void polarRegionsGetMidnightSunAndPolarNight() {
		assertEquals(1.0, Daylight.dayLength(72, YearCycle.SUMMER_SOLSTICE));
		assertEquals(0.0, Daylight.dayLength(72, YearCycle.WINTER_SOLSTICE));
		// Just outside the polar circle there is always some sun and some night.
		double edge = Daylight.dayLength(65, YearCycle.WINTER_SOLSTICE);
		assertTrue(edge > 0.0 && edge < 0.2, "65° midwinter " + edge);
	}

	@Test
	void theSouthernHemisphereIsMirrored() {
		for (int i = 0; i < 100; i++) {
			double t = i / 100.0;
			assertEquals(1.0 - Daylight.dayLength(45, t), Daylight.dayLength(-45, t), 1e-9);
		}
	}
}
