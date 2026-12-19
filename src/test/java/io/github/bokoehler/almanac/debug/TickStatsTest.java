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

		TickStats.Snapshot empty = stats.snapshotAndReset();
		assertEquals(0, empty.ticks());
		assertEquals(0.0, empty.averageMillis());
		assertEquals(0, empty.spikes());
	}
}
