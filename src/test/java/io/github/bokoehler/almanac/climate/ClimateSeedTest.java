package io.github.bokoehler.almanac.climate;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClimateSeedTest {
	@Test
	void theSameWorldAlwaysGetsTheSameClimateSeed() {
		assertEquals(ClimateSeed.fromWorldSeed(12345L), ClimateSeed.fromWorldSeed(12345L));
		assertNotEquals(0L, ClimateSeed.fromWorldSeed(0L));
	}

	@Test
	void neighbouringWorldSeedsGetUnrelatedClimateSeeds() {
		Set<Long> seen = new HashSet<>();
		for (long seed = -500; seed < 500; seed++) {
			assertTrue(seen.add(ClimateSeed.fromWorldSeed(seed)), "collision at " + seed);
		}
		long a = ClimateSeed.fromWorldSeed(1L);
		long b = ClimateSeed.fromWorldSeed(2L);
		int differentBits = Long.bitCount(a ^ b);
		assertTrue(differentBits > 16 && differentBits < 48, "bits that differ: " + differentBits);
	}

	@Test
	void itIsNotTheReversibleHash() {
		assertNotEquals(ClimateHash.hash(42L), ClimateSeed.fromWorldSeed(42L));
		assertNotEquals(42L, ClimateSeed.fromWorldSeed(42L));
	}
}
