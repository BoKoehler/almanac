package io.github.bokoehler.almanac.climate;

/**
 * Smooth noise from -1 to 1 that varies over about {@link #CELL} blocks, so neighbouring groves turn a
 * few days apart instead of a whole forest at once.
 *
 * <p>Tinting calls this for every block it colours, on the chunk-building threads, so it is built for
 * speed: one table made from the seed up front, then only integer hashing and table reads. Immutable
 * after construction, so any thread may use it.
 */
public final class TintPatches {
	/** Size of a patch of trees that turns together, in blocks. */
	static final double CELL = 20.0;
	private static final int TABLE_SIZE = 1024;
	private static final long SALT = 0x5EA5_0C01L;

	private final float[] corners = new float[TABLE_SIZE];

	public TintPatches(long seed) {
		for (int i = 0; i < TABLE_SIZE; i++) {
			corners[i] = (float) (ClimateHash.unit(ClimateHash.hash(seed, SALT, i)) * 2.0 - 1.0);
		}
	}

	/** This spot's timing: -1 to 1. The same for every world with the same seed. */
	public double at(double x, double z) {
		double fx = x / CELL;
		double fz = z / CELL;
		double floorX = Math.floor(fx);
		double floorZ = Math.floor(fz);
		int x0 = (int) floorX;
		int z0 = (int) floorZ;
		double tx = SeasonalTints.smooth(fx - floorX);
		double tz = SeasonalTints.smooth(fz - floorZ);
		double top = SeasonalTints.lerp(corner(x0, z0), corner(x0 + 1, z0), tx);
		double bottom = SeasonalTints.lerp(corner(x0, z0 + 1), corner(x0 + 1, z0 + 1), tx);
		return SeasonalTints.lerp(top, bottom, tz);
	}

	/** Which of the {@link SeasonalTints#PATCH_STEPS} timing variations this spot uses. */
	public int index(double x, double z) {
		return SeasonalTints.patchIndex(at(x, z));
	}

	private float corner(int x, int z) {
		int h = x * 0x9E3779B1 + z * 0x7FEB352D;
		h ^= h >>> 15;
		h *= 0x846CA68B;
		h ^= h >>> 16;
		return corners[h & (TABLE_SIZE - 1)];
	}
}
