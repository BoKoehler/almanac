package io.github.bokoehler.almanac.climate;

/**
 * Deterministic hashing for the climate engine (SplitMix64). Unlike {@link java.util.Random}, the
 * output is fixed by this code, so it never changes between Java versions or machines.
 */
public final class ClimateHash {
	private static final long GOLDEN_GAMMA = 0x9E3779B97F4A7C15L;

	private ClimateHash() {
	}

	/** Scrambles all 64 bits of {@code z} (the SplitMix64 finalizer). */
	public static long mix(long z) {
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	/** Combines a seed with any number of values into one well-mixed hash. */
	public static long hash(long seed, long... values) {
		long h = mix(seed + GOLDEN_GAMMA);
		for (long value : values) {
			h = mix(h + GOLDEN_GAMMA + mix(value));
		}
		return h;
	}

	/** A number from 0 (inclusive) to 1 (exclusive) taken from a hash. */
	public static double unit(long hash) {
		return (hash >>> 11) * 0x1.0p-53;
	}

	/** A number from -1 (inclusive) to 1 (exclusive) taken from a hash. */
	public static double signed(long hash) {
		return unit(hash) * 2.0 - 1.0;
	}
}
