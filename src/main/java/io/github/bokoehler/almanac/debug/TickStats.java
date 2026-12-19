package io.github.bokoehler.almanac.debug;

import java.util.Arrays;

/**
 * Collects server tick durations between reports. Pure Java, used only from the server thread.
 *
 * <p>Percentiles come from a fixed histogram of 0.1 ms buckets up to {@link #HISTOGRAM_MILLIS}; slower
 * ticks share the last bucket, and a percentile that lands there reports the slowest tick. Recording a
 * tick is a few additions, with no allocation.
 */
public final class TickStats {
	/** Width of one histogram bucket. */
	public static final double BUCKET_MILLIS = 0.1;
	/** Ticks at or above this length all fall in the last bucket. */
	public static final int HISTOGRAM_MILLIS = 250;

	private static final long BUCKET_NANOS = 100_000L;
	private static final int BUCKETS = (int) Math.round(HISTOGRAM_MILLIS / BUCKET_MILLIS) + 1;

	private final int[] histogram = new int[BUCKETS];
	private long ticks;
	private long totalNanos;
	private long maxNanos;
	private long spikes;

	public void record(long durationNanos, long spikeThresholdNanos) {
		long duration = Math.max(durationNanos, 0L);
		ticks++;
		totalNanos += duration;
		if (duration > maxNanos) {
			maxNanos = duration;
		}
		if (duration > spikeThresholdNanos) {
			spikes++;
		}
		histogram[(int) Math.min(duration / BUCKET_NANOS, BUCKETS - 1)]++;
	}

	public long ticks() {
		return ticks;
	}

	/** Returns the numbers collected since the last call and starts a new window. */
	public Snapshot snapshotAndReset() {
		Snapshot snapshot = new Snapshot(
				ticks,
				ticks == 0 ? 0.0 : totalNanos / (double) ticks / 1_000_000.0,
				percentile(0.50),
				percentile(0.99),
				maxNanos / 1_000_000.0,
				spikes);
		ticks = 0;
		totalNanos = 0;
		maxNanos = 0;
		spikes = 0;
		Arrays.fill(histogram, 0);
		return snapshot;
	}

	/**
	 * The tick length that {@code fraction} of ticks were at or below, to the bucket's upper edge (and
	 * never above the slowest tick seen). Zero when nothing was recorded.
	 */
	private double percentile(double fraction) {
		if (ticks == 0) {
			return 0.0;
		}
		long rank = Math.max(1L, (long) Math.ceil(fraction * ticks));
		long seen = 0;
		for (int i = 0; i < BUCKETS; i++) {
			seen += histogram[i];
			if (seen >= rank) {
				return i == BUCKETS - 1 ? maxNanos / 1_000_000.0 : Math.min((i + 1) * BUCKET_MILLIS, maxNanos / 1_000_000.0);
			}
		}
		return maxNanos / 1_000_000.0;
	}

	/** Tick-time summary for one reporting window. */
	public record Snapshot(long ticks, double averageMillis, double medianMillis, double p99Millis,
			double maxMillis, long spikes) {
	}
}
