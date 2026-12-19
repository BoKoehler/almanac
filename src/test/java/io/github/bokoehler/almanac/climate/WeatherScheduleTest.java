package io.github.bokoehler.almanac.climate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeatherScheduleTest {
	private static final WeatherSchedule SCHEDULE = new WeatherSchedule(new YearVariation(987_654_321L, 1.0), 1.0);
	private static final int SLOTS = 200_000;

	@Test
	void shareOfRainySlotsMatchesTheChance() {
		for (double chance : new double[] {0.05, 0.18, 0.4, 0.7, 0.85}) {
			int wet = 0;
			for (int s = 0; s < SLOTS; s++) {
				if (state(s, chance, 0.0).precipitating()) {
					wet++;
				}
			}
			assertEquals(chance, wet / (double) SLOTS, 0.01, "chance " + chance);
		}
	}

	@Test
	void rainComesInSpells() {
		int spells = 0;
		int wetSlots = 0;
		boolean previous = false;
		for (int s = 0; s < SLOTS; s++) {
			boolean wet = state(s, 0.18, 0.0).precipitating();
			if (wet) {
				wetSlots++;
				if (!previous) {
					spells++;
				}
			}
			previous = wet;
		}
		assertEquals(WeatherSchedule.MEAN_RAIN_SPELL, wetSlots / (double) spells, 0.1);
	}

	@Test
	void noChanceMeansNoRainAndThunderOnlyWhenRaining() {
		int thunder = 0;
		int wet = 0;
		for (int s = 0; s < 20_000; s++) {
			assertEquals(WeatherState.CLEAR, state(s, 0.0, 1.0));
			WeatherState state = state(s, 0.5, 0.25);
			if (state == WeatherState.THUNDER) {
				thunder++;
			}
			if (state.precipitating()) {
				wet++;
			}
			assertNotEquals(WeatherState.THUNDER, state(s, 0.5, 0.0));
		}
		assertEquals(0.25, thunder / (double) wet, 0.02);
	}

	@Test
	void sameInputsSameWeatherAndSeedsDiffer() {
		WeatherSchedule copy = new WeatherSchedule(new YearVariation(987_654_321L, 1.0), 1.0);
		WeatherSchedule other = new WeatherSchedule(new YearVariation(123L, 1.0), 1.0);
		int differences = 0;
		for (long day = 0; day < 500; day++) {
			for (int slot = 0; slot < WeatherSchedule.SLOTS_PER_DAY; slot++) {
				WeatherState state = SCHEDULE.state(day, slot, 0.3, 0.2);
				assertEquals(state, copy.state(day, slot, 0.3, 0.2));
				if (state != other.state(day, slot, 0.3, 0.2)) {
					differences++;
				}
			}
		}
		assertTrue(differences > 200, "different seeds give different weather: " + differences);
	}

	@Test
	void autumnIsWetterThanSpringAndSummerThundersMore() {
		WeatherSchedule plain = new WeatherSchedule(YearVariation.none(), 1.0);
		double autumn = plain.rainChance(1, 0.62);
		double spring = plain.rainChance(1, 0.12);
		assertTrue(autumn > spring, autumn + " > " + spring);
		assertEquals(WeatherSchedule.BASE_RAIN_CHANCE, (autumn + spring) / 2.0, 0.005);

		assertTrue(WeatherSchedule.thunderShare(0.42, 1) > 3 * WeatherSchedule.thunderShare(0.92, 1));
		assertTrue(WeatherSchedule.thunderShare(0.42, 1) > WeatherSchedule.thunderShare(0.42, 3), "afternoon beats night");
	}

	@Test
	void rainFrequencyScalesTheChanceAndIsClamped() {
		WeatherSchedule dry = new WeatherSchedule(YearVariation.none(), 0.0);
		WeatherSchedule wet = new WeatherSchedule(YearVariation.none(), 2.0);
		WeatherSchedule plain = new WeatherSchedule(YearVariation.none(), 1.0);
		assertEquals(0.0, dry.rainChance(1, 0.3));
		assertEquals(2.0 * plain.rainChance(1, 0.3), wet.rainChance(1, 0.3), 1e-12);
		assertEquals(WeatherSchedule.MAX_RAIN_FREQUENCY, new WeatherSchedule(YearVariation.none(), 99).rainFrequency());
		assertEquals(1.0, new WeatherSchedule(YearVariation.none(), Double.NaN).rainFrequency());
	}

	@Test
	void aDroughtYearHasLessRain() {
		YearVariation variation = new YearVariation(31337L, 1.0);
		long year = 1;
		while (!variation.personality(year).has(YearTrait.DROUGHT_SUMMER)) {
			year++;
		}
		WeatherSchedule schedule = new WeatherSchedule(variation, 1.0);
		double middle = (YearTrait.DROUGHT_SUMMER.windowStart() + YearTrait.DROUGHT_SUMMER.windowEnd()) / 2.0;
		assertTrue(schedule.rainChance(year, middle) < new WeatherSchedule(YearVariation.none(), 1.0).rainChance(year, middle));
	}

	@Test
	void slotsSplitTheDayIntoQuarters() {
		assertEquals(0, WeatherSchedule.slot(0.0));
		assertEquals(0, WeatherSchedule.slot(0.2499));
		assertEquals(1, WeatherSchedule.slot(0.25));
		assertEquals(3, WeatherSchedule.slot(0.9999));
		assertEquals(0, WeatherSchedule.slot(1.0));
		assertEquals(0.625, WeatherSchedule.slotMiddle(2));
	}

	@Test
	void windIsSmoothMostlyWesterlyAndStrongerInStorms() {
		double fromWest = 0;
		double previousStrength = SCHEDULE.wind(0, 0, 0.3, WeatherState.CLEAR).strength();
		double biggestStep = 0;
		double calm = 0;
		double stormy = 0;
		int samples = 0;
		for (long day = 0; day < 400; day++) {
			for (int step = 0; step < 24; step++) {
				double dayFraction = step / 24.0;
				Wind wind = SCHEDULE.wind(day, dayFraction, 0.3, WeatherState.CLEAR);
				// Westerly: the air moves towards +X.
				fromWest += wind.flowX() / Math.max(wind.strength(), 1e-9);
				biggestStep = Math.max(biggestStep, Math.abs(wind.strength() - previousStrength));
				previousStrength = wind.strength();
				calm += wind.strength();
				stormy += SCHEDULE.wind(day, dayFraction, 0.3, WeatherState.THUNDER).strength();
				samples++;
			}
		}
		assertTrue(fromWest / samples > 0.1, "mostly westerly: " + fromWest / samples);
		assertTrue(biggestStep < 0.15, "no sudden jumps within clear weather: " + biggestStep);
		assertTrue(stormy / samples > calm / samples + 0.25);
	}

	private static WeatherState state(int s, double chance, double thunder) {
		return SCHEDULE.state(s / WeatherSchedule.SLOTS_PER_DAY, s % WeatherSchedule.SLOTS_PER_DAY, chance, thunder);
	}
}
