package io.github.bokoehler.almanac.climate;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * The traits one year rolled, such as "mild winter" and "wet spring". Rolled from the climate seed and
 * the year alone, so every machine that knows the seed knows every year's personality in advance, which
 * is what lets villagers and the almanac hint at it.
 *
 * <p>Odds per year: winter is mild 25% or brutal 20%; spring is wet 25% and has a late frost 15%; summer
 * is a drought 15%, hot 20% or cool 15%; autumn is warm 15% or brings early snow 15%. On average a year
 * has about 1.6 traits, and about one year in eight has none.
 *
 * @param year   1-based calendar year
 * @param traits in a fixed order (by {@link YearTrait} ordinal), so sums over them are deterministic
 */
public record YearPersonality(long year, Set<YearTrait> traits) {
	private static final long SALT = 0x59454152_54524149L; // "YEARTRAI"

	public YearPersonality {
		EnumSet<YearTrait> copy = EnumSet.noneOf(YearTrait.class);
		copy.addAll(traits);
		traits = Collections.unmodifiableSet(copy);
	}

	/** A year with no traits. */
	public static YearPersonality calm(long year) {
		return new YearPersonality(year, Set.of());
	}

	/** The personality of {@code year} for a world with this climate seed. Years before 1 are calm. */
	public static YearPersonality roll(long climateSeed, long year) {
		if (year < 1) {
			return calm(year);
		}
		EnumSet<YearTrait> traits = EnumSet.noneOf(YearTrait.class);

		double winter = roll(climateSeed, year, 0);
		if (winter < 0.25) {
			traits.add(YearTrait.MILD_WINTER);
		} else if (winter < 0.45) {
			traits.add(YearTrait.BRUTAL_WINTER);
		}

		if (roll(climateSeed, year, 1) < 0.25) {
			traits.add(YearTrait.WET_SPRING);
		}
		if (roll(climateSeed, year, 2) < 0.15) {
			traits.add(YearTrait.LATE_FROST);
		}

		double summer = roll(climateSeed, year, 3);
		if (summer < 0.15) {
			traits.add(YearTrait.DROUGHT_SUMMER);
		} else if (summer < 0.35) {
			traits.add(YearTrait.HOT_SUMMER);
		} else if (summer < 0.50) {
			traits.add(YearTrait.COOL_SUMMER);
		}

		double autumn = roll(climateSeed, year, 4);
		if (autumn < 0.15) {
			traits.add(YearTrait.WARM_AUTUMN);
		} else if (autumn < 0.30) {
			traits.add(YearTrait.EARLY_SNOW);
		}

		return new YearPersonality(year, traits);
	}

	public boolean has(YearTrait trait) {
		return traits.contains(trait);
	}

	private static double roll(long climateSeed, long year, int slot) {
		return ClimateHash.unit(ClimateHash.hash(climateSeed, SALT, year, slot));
	}
}
