package io.github.bokoehler.almanac.world;

import com.mojang.serialization.JsonOps;
import io.github.bokoehler.almanac.climate.WeatherRecord;
import io.github.bokoehler.almanac.climate.WeatherState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeatherLogTest {
	private static int rainyMorning() {
		return WeatherRecord.withSlot(WeatherRecord.EMPTY, 0, WeatherState.RAIN);
	}

	@Test
	void addsDaysInOrderAndUpdatesToday() {
		WeatherLog log = WeatherLog.EMPTY.with(10, 1).with(11, 2).with(11, 3);
		assertEquals(10, log.firstDay());
		assertEquals(11, log.lastDay());
		assertEquals(1, log.get(10));
		assertEquals(3, log.get(11));
		assertEquals(WeatherRecord.EMPTY, log.get(9));
		assertEquals(WeatherRecord.EMPTY, log.get(12));
		assertTrue(log.contains(10));
		assertFalse(log.contains(12));
	}

	@Test
	void fillsGapsAndDropsTheOldestDays() {
		WeatherLog log = WeatherLog.EMPTY.with(0, 7).with(3, 8);
		assertEquals(4, log.size());
		assertEquals(WeatherRecord.EMPTY, log.get(1));
		assertEquals(8, log.get(3));

		for (long day = 4; day < WeatherLog.MAX_DAYS + 10; day++) {
			log = log.with(day, (int) day);
		}
		assertEquals(WeatherLog.MAX_DAYS, log.size());
		assertEquals(10, log.firstDay());
		assertEquals(10, log.get(10));
		assertEquals(WeatherRecord.EMPTY, log.get(9));

		WeatherLog far = log.with(log.lastDay() + 5000, 5);
		assertEquals(WeatherLog.MAX_DAYS, far.size());
		assertEquals(5, far.get(far.lastDay()));
	}

	@Test
	void isImmutable() {
		int[] days = {1, 2, 3};
		WeatherLog log = new WeatherLog(5, days);
		days[0] = 99;
		assertEquals(1, log.get(5));
		WeatherLog changed = log.with(5, 42);
		assertEquals(1, log.get(5));
		assertEquals(42, changed.get(5));
	}

	@Test
	void savesAndLoads() {
		WeatherLog log = WeatherLog.EMPTY.with(100, rainyMorning()).with(101, WeatherRecord.OVERRIDDEN);
		var json = WeatherLog.CODEC.encodeStart(JsonOps.INSTANCE, log).getOrThrow();
		WeatherLog loaded = WeatherLog.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
		assertEquals(log, loaded);
		assertEquals(WeatherState.RAIN, WeatherRecord.slot(loaded.get(100), 0));
	}
}
