package io.github.bokoehler.almanac.debug;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TickStatsTest {
	private static final long MS = 1_000_000L;

	@Test
	void summarizesAWindowAndResets() {
		TickStats stats = new TickStats();
		stats.record(2 * MS, 50 * MS);
		stats.record(4 * MS, 50 * MS);
		stats.record(60 * MS, 50 * MS);

		TickStats.Snapshot snapshot = stats.snapshotAndReset();
		assertEquals(3, snapshot.ticks());
		assertEquals(22.0, snapshot.averageMillis(), 1e-9);
		assertEquals(60.0, snapshot.maxMillis(), 1e-9);
		assertEquals(1, snapshot.spikes());
		assertEquals(4.1, snapshot.medianMillis(), 1e-9);
		assertEquals(60.0, snapshot.p99Millis(), 1e-9);

		TickStats.Snapshot empty = stats.snapshotAndReset();
		assertEquals(0, empty.ticks());
		assertEquals(0.0, empty.averageMillis());
		assertEquals(0, empty.spikes());
		assertEquals(0.0, empty.medianMillis());
		assertEquals(0.0, empty.p99Millis());
	}

	@Test
	void percentilesComeFromTheWholeWindow() {
		TickStats stats = new TickStats();
		for (int i = 0; i < 990; i++) {
			stats.record(MS + MS / 4, 50 * MS);
		}
		for (int i = 0; i < 10; i++) {
			stats.record(30 * MS, 50 * MS);
		}
		TickStats.Snapshot snapshot = stats.snapshotAndReset();
		assertEquals(1.3, snapshot.medianMillis(), 1e-9);
		assertEquals(1.3, snapshot.p99Millis(), 1e-9);

		stats.record(MS, 50 * MS);
		for (int i = 0; i < 99; i++) {
			stats.record(20 * MS, 50 * MS);
		}
		assertEquals(20.0, stats.snapshotAndReset().p99Millis(), 1e-9);
	}

	@Test
	void ticksPastTheHistogramStillCountAsTheirOwnLength() {
		TickStats stats = new TickStats();
		stats.record(900 * MS, 50 * MS);
		TickStats.Snapshot snapshot = stats.snapshotAndReset();
		assertEquals(900.0, snapshot.maxMillis(), 1e-9);
		assertEquals(900.0, snapshot.medianMillis(), 1e-9);
	}
}
