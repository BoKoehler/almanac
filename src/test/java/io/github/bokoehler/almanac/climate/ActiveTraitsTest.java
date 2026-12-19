package io.github.bokoehler.almanac.climate;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ActiveTraitsTest {
	/** The first year that rolled a mild winter, so the test doesn't depend on a hand-picked seed. */
	private static long yearWith(YearVariation variation, YearTrait trait) {
		for (long year = 1; year < 500; year++) {
			if (variation.personality(year).has(trait)) {
				return year;
			}
		}
		throw new AssertionError("no year with " + trait);
	}

	@Test
	void aTraitShowsOnlyInsideItsWindow() {
		YearVariation variation = new YearVariation(31337L, 1.0);
		long year = yearWith(variation, YearTrait.MILD_WINTER);
		assertTrue(has(variation.activeTraits(year, 0.88), YearTrait.MILD_WINTER), "mid-winter");
		assertTrue(!has(variation.activeTraits(year, 0.40), YearTrait.MILD_WINTER), "mid-summer");
		assertTrue(has(variation.activeTraits(year + 1, 0.02), YearTrait.MILD_WINTER), "last year's winter reaches into early spring");
	}

	@Test
	void strongestFirstAndNothingWhenYearsDontVary() {
		YearVariation variation = new YearVariation(31337L, 1.0);
		for (long year = 1; year < 50; year++) {
			for (double t = 0; t < 1; t += 0.01) {
				List<YearVariation.ActiveTrait> active = variation.activeTraits(year, t);
				for (int i = 1; i < active.size(); i++) {
					assertTrue(active.get(i - 1).strength() >= active.get(i).strength());
				}
				active.forEach(trait -> assertTrue(trait.strength() > 0 && trait.strength() <= 1));
			}
		}
		assertEquals(List.of(), new YearVariation(31337L, 0.0).activeTraits(yearWith(variation, YearTrait.MILD_WINTER), 0.88));
	}

	private static boolean has(List<YearVariation.ActiveTrait> active, YearTrait trait) {
		return active.stream().anyMatch(a -> a.trait() == trait);
	}
}
