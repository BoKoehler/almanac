package io.github.bokoehler.almanac.climate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TintPatchesTest {
	@Test
	void sameSeedSamePatches() {
		TintPatches a = new TintPatches(42L);
		TintPatches b = new TintPatches(42L);
		TintPatches other = new TintPatches(43L);
		boolean differs = false;
		for (int x = -500; x <= 500; x += 37) {
			for (int z = -500; z <= 500; z += 41) {
				assertEquals(a.at(x, z), b.at(x, z));
				differs |= a.at(x, z) != other.at(x, z);
			}
		}
		assertTrue(differs, "another seed gives other patches");
	}

	@Test
	void valuesStayInRangeAndChangeSmoothly() {
		TintPatches patches = new TintPatches(7L);
		for (int x = -2000; x <= 2000; x += 3) {
			for (int z = -60; z <= 60; z += 3) {
				double value = patches.at(x, z);
				assertTrue(value >= -1.0 && value <= 1.0, "value " + value);
				assertTrue(Math.abs(value - patches.at(x + 1, z)) < 0.2, "neighbouring blocks differ little at " + x + ", " + z);
				assertTrue(Math.abs(value - patches.at(x, z + 1)) < 0.2, "neighbouring blocks differ little at " + x + ", " + z);
			}
		}
		// Far beyond the world border too, without overflow.
		double far = patches.at(29_999_999.5, -29_999_999.5);
		assertTrue(far >= -1.0 && far <= 1.0);
	}

	@Test
	void aWideAreaHasEarlyAndLateGroves() {
		TintPatches patches = new TintPatches(123L);
		boolean[] seen = new boolean[SeasonalTints.PATCH_STEPS];
		for (int x = 0; x < 2000; x += 4) {
			for (int z = 0; z < 2000; z += 4) {
				seen[patches.index(x, z)] = true;
			}
		}
		assertTrue(seen[1] && seen[SeasonalTints.PATCH_STEPS - 2], "both early and late groves occur");
		assertNotEquals(patches.index(0, 0), -1);
	}

	@Test
	void indexCoversEveryStep() {
		assertEquals(0, SeasonalTints.patchIndex(-1.0));
		assertEquals(SeasonalTints.PATCH_STEPS - 1, SeasonalTints.patchIndex(1.0));
		for (int i = 0; i < SeasonalTints.PATCH_STEPS; i++) {
			assertEquals(i, SeasonalTints.patchIndex(SeasonalTints.patchValue(i)));
		}
	}
}
