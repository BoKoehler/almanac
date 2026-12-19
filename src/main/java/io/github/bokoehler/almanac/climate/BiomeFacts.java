package io.github.bokoehler.almanac.climate;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * What the game says about a biome, which is all the classifier needs.
 *
 * @param temperature       the biome's base temperature on vanilla's scale (snow below 0.15)
 * @param downfall          vanilla's downfall, 0 (dry) to 1 (wet)
 * @param hasPrecipitation  whether vanilla ever rains or snows there
 * @param frozen            vanilla's {@code frozen} temperature modifier (frozen oceans)
 * @param kinds             what the biome's tags say it is
 */
public record BiomeFacts(double temperature, double downfall, boolean hasPrecipitation, boolean frozen,
		Set<BiomeKind> kinds) {
	public BiomeFacts {
		EnumSet<BiomeKind> copy = EnumSet.noneOf(BiomeKind.class);
		copy.addAll(kinds);
		kinds = Collections.unmodifiableSet(copy);
	}

	public boolean is(BiomeKind kind) {
		return kinds.contains(kind);
	}

	public boolean isAny(BiomeKind... options) {
		for (BiomeKind kind : options) {
			if (kinds.contains(kind)) {
				return true;
			}
		}
		return false;
	}
}
