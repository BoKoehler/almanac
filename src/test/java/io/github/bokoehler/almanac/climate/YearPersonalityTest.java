package io.github.bokoehler.almanac.climate;

import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class YearPersonalityTest {
	@Test
	void sameSeedAndYearAlwaysRollTheSameTraits() {
		for (long year = 1; year <= 50; year++) {
			assertEquals(YearPersonality.roll(42L, year), YearPersonality.roll(42L, year));
		}
	}

	@Test
	void differentSeedsGiveDifferentHistories() {
		int differences = 0;
		for (long year = 1; year <= 50; year++) {
			if (!YearPersonality.roll(1L, year).traits().equals(YearPersonality.roll(2L, year).traits())) {
				differences++;
			}
		}
		assertTrue(differences > 25, "only " + differences + " of 50 years differ");
	}

	@Test
	void traitsAppearAtTheirStatedOdds() {
		Map<YearTrait, Integer> counts = new EnumMap<>(YearTrait.class);
		int years = 20_000;
		for (long year = 1; year <= years; year++) {
			for (YearTrait trait : YearPersonality.roll(99L, year).traits()) {
				counts.merge(trait, 1, Integer::sum);
			}
		}
		Map<YearTrait, Double> expected = Map.of(
				YearTrait.MILD_WINTER, 0.25, YearTrait.BRUTAL_WINTER, 0.20, YearTrait.WET_SPRING, 0.25,
				YearTrait.LATE_FROST, 0.15, YearTrait.DROUGHT_SUMMER, 0.15, YearTrait.HOT_SUMMER, 0.20,
				YearTrait.COOL_SUMMER, 0.15, YearTrait.WARM_AUTUMN, 0.15, YearTrait.EARLY_SNOW, 0.15);
		for (YearTrait trait : YearTrait.values()) {
			double share = counts.getOrDefault(trait, 0) / (double) years;
			assertEquals(expected.get(trait), share, 0.015, trait.name());
		}
	}

	@Test
	void oppositeTraitsNeverMeet() {
		for (long year = 1; year <= 5_000; year++) {
			YearPersonality p = YearPersonality.roll(7L, year);
			assertFalse(p.has(YearTrait.MILD_WINTER) && p.has(YearTrait.BRUTAL_WINTER));
			assertFalse(p.has(YearTrait.WARM_AUTUMN) && p.has(YearTrait.EARLY_SNOW));
			int summers = (p.has(YearTrait.DROUGHT_SUMMER) ? 1 : 0) + (p.has(YearTrait.HOT_SUMMER) ? 1 : 0)
					+ (p.has(YearTrait.COOL_SUMMER) ? 1 : 0);
			assertTrue(summers <= 1);
		}
	}

	@Test
	void yearsBeforeTheFirstAreCalm() {
		assertTrue(YearPersonality.roll(5L, 0).traits().isEmpty());
		assertNotEquals(YearPersonality.calm(1), YearPersonality.calm(2));
	}

	@Test
	void traitWindowsFadeInAndOut() {
		for (YearTrait trait : YearTrait.values()) {
			assertEquals(0.0, trait.strength(trait.windowStart()), trait.name());
			assertEquals(0.0, trait.strength(trait.windowEnd()), trait.name());
			assertEquals(1.0, trait.strength((trait.windowStart() + trait.windowEnd()) / 2), trait.name());
			// Step by one in-game hour of a year with 28-day seasons: no trait switches on or off at once.
			double hour = 1.0 / (4 * 28 * 24);
			double previous = 0;
			for (double t = 0; t <= 2.0; t += hour) {
				double s = trait.strength(t);
				assertTrue(Math.abs(s - previous) < 0.05, trait + " jumps at " + t);
				previous = s;
			}
		}
	}
}
