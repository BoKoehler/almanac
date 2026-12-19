package io.github.bokoehler.almanac.climate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeatherRecordTest {
	@Test
	void slotsAndFlagsPackIntoOneInt() {
		int record = WeatherRecord.EMPTY;
		for (int slot = 0; slot < 4; slot++) {
			assertNull(WeatherRecord.slot(record, slot));
		}
		record = WeatherRecord.withSlot(record, 0, WeatherState.CLEAR);
		record = WeatherRecord.withSlot(record, 1, WeatherState.THUNDER);
		record = WeatherRecord.withSlot(record, 3, WeatherState.RAIN);
		record = WeatherRecord.withFlags(record, WeatherRecord.OVERRIDDEN);
		assertEquals(WeatherState.CLEAR, WeatherRecord.slot(record, 0));
		assertEquals(WeatherState.THUNDER, WeatherRecord.slot(record, 1));
		assertNull(WeatherRecord.slot(record, 2));
		assertEquals(WeatherState.RAIN, WeatherRecord.slot(record, 3));
		assertTrue(WeatherRecord.has(record, WeatherRecord.OVERRIDDEN));
		assertFalse(WeatherRecord.has(record, WeatherRecord.NOT_DRIVEN));
		assertEquals(2, WeatherRecord.precipitatingSlots(record));

		record = WeatherRecord.withSlot(record, 1, WeatherState.CLEAR);
		assertEquals(WeatherState.CLEAR, WeatherRecord.slot(record, 1));
		assertEquals(WeatherState.RAIN, WeatherRecord.slot(record, 3), "other slots untouched");
		assertThrows(IllegalArgumentException.class, () -> WeatherRecord.slot(0, 4));
	}

	@Test
	void tallyLogsTheLongestWeatherAndKeepsUnseenSlots() {
		WeatherRecord.Tally tally = new WeatherRecord.Tally();
		assertTrue(tally.isEmpty());
		for (int i = 0; i < 100; i++) {
			tally.add(0, WeatherState.CLEAR);
		}
		for (int i = 0; i < 3; i++) {
			tally.add(0, WeatherState.RAIN);
		}
		for (int i = 0; i < 10; i++) {
			tally.add(1, WeatherState.RAIN);
			tally.add(1, WeatherState.THUNDER);
		}
		tally.flag(WeatherRecord.NOT_DRIVEN);

		int previous = WeatherRecord.withSlot(WeatherRecord.EMPTY, 2, WeatherState.RAIN);
		int record = tally.writeOver(previous);
		assertEquals(WeatherState.CLEAR, WeatherRecord.slot(record, 0), "a few ticks of rain don't count");
		assertEquals(WeatherState.THUNDER, WeatherRecord.slot(record, 1), "ties go to the wetter weather");
		assertEquals(WeatherState.RAIN, WeatherRecord.slot(record, 2), "kept from before");
		assertNull(WeatherRecord.slot(record, 3));
		assertTrue(WeatherRecord.has(record, WeatherRecord.NOT_DRIVEN));

		tally.clear();
		assertTrue(tally.isEmpty());
		assertEquals(previous, tally.writeOver(previous));
	}

	@Test
	void windNamesItsDirectionAndForce() {
		assertEquals("n", new Wind(0, 0.5).compassPoint());
		assertEquals("n", new Wind(359, 0.5).compassPoint());
		assertEquals("ne", new Wind(40, 0.5).compassPoint());
		assertEquals("w", new Wind(270, 0.5).compassPoint());
		assertEquals("nw", new Wind(-45, 0.5).compassPoint());
		assertEquals(Wind.Force.CALM, new Wind(0, 0.05).force());
		assertEquals(Wind.Force.GALE, new Wind(0, 0.9).force());
		// A north wind blows towards +Z (south); an east wind towards -X.
		assertEquals(1.0, new Wind(0, 1).flowZ(), 1e-9);
		assertEquals(-1.0, new Wind(90, 1).flowX(), 1e-9);
		assertEquals(1.0, new Wind(0, 3).strength());
	}
}
