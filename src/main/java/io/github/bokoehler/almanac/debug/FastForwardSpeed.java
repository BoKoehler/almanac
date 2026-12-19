package io.github.bokoehler.almanac.debug;

/** The clock arithmetic behind {@code /almanac fastforward}, kept free of game classes so it can be unit tested. */
public final class FastForwardSpeed {
	public static final long TICKS_PER_DAY = 24_000L;
	/** Vanilla's {@code /time rate} allows up to 1000 clock ticks per server tick: 1.2 seconds per day. */
	public static final float MAX_RATE = 1000.0F;
	public static final double MIN_SECONDS_PER_DAY = TICKS_PER_DAY / (MAX_RATE * 20.0);
	public static final double MAX_SECONDS_PER_DAY = 60.0;
	public static final double DEFAULT_SECONDS_PER_DAY = 2.0;

	private FastForwardSpeed() {
	}

	/** The overworld clock rate that makes one day last {@code secondsPerDay} real seconds at 20 TPS. */
	public static float rate(double secondsPerDay) {
		double seconds = Double.isNaN(secondsPerDay) ? DEFAULT_SECONDS_PER_DAY
				: Math.clamp(secondsPerDay, MIN_SECONDS_PER_DAY, MAX_SECONDS_PER_DAY);
		return (float) Math.min(MAX_RATE, TICKS_PER_DAY / (seconds * 20.0));
	}

	/**
	 * The rate for the next server tick: the full rate, or exactly what is left on the last tick so the
	 * clock stops on the target instead of overshooting into another day. The clock keeps a fraction
	 * below one tick, so {@code floor(fraction + remaining)} is exactly {@code remaining}.
	 */
	public static float stepRate(long remainingTicks, float rate) {
		return remainingTicks < rate ? (float) Math.max(remainingTicks, 0L) : rate;
	}

	/** Whole days finished so far, given the clock ticks still to go. */
	public static int daysDone(int days, long remainingTicks) {
		long left = Math.ceilDiv(Math.max(remainingTicks, 0L), TICKS_PER_DAY);
		return (int) Math.clamp(days - left, 0L, days);
	}
}
