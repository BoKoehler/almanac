package io.github.bokoehler.almanac.debug;

/**
 * Collects server tick durations between reports. Pure Java, used only from the server thread.
 */
public final class TickStats {
	private long ticks;
	private long totalNanos;
	private long maxNanos;
	private long spikes;

	public void record(long durationNanos, long spikeThresholdNanos) {
		ticks++;
		totalNanos += durationNanos;
		if (durationNanos > maxNanos) {
			maxNanos = durationNanos;
		}
		if (durationNanos > spikeThresholdNanos) {
			spikes++;
		}
	}

	public long ticks() {
		return ticks;
	}

	/** Returns the numbers collected since the last call and starts a new window. */
	public Snapshot snapshotAndReset() {
		Snapshot snapshot = new Snapshot(
				ticks,
				ticks == 0 ? 0.0 : totalNanos / (double) ticks / 1_000_000.0,
				maxNanos / 1_000_000.0,
				spikes);
		ticks = 0;
		totalNanos = 0;
		maxNanos = 0;
		spikes = 0;
		return snapshot;
	}

	/** Tick-time summary for one reporting window. */
	public record Snapshot(long ticks, double averageMillis, double maxMillis, long spikes) {
	}
}
