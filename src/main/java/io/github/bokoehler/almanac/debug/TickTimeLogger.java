package io.github.bokoehler.almanac.debug;

import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.config.AlmanacConfig;
import io.github.bokoehler.almanac.config.Feature;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import java.util.Locale;

/**
 * When {@link Feature#TICK_LOGGER} is on, measures every full server tick and logs a summary at the
 * configured interval. Used to check that features cause no tick-time spikes.
 */
public final class TickTimeLogger {
	private static final int TICKS_PER_SECOND = 20;

	private final TickStats stats = new TickStats();
	private long tickStartNanos = -1;

	private TickTimeLogger() {
	}

	public static void register() {
		TickTimeLogger logger = new TickTimeLogger();
		ServerTickEvents.START_SERVER_TICK.register(server -> logger.onTickStart());
		ServerTickEvents.END_SERVER_TICK.register(server -> logger.onTickEnd());
	}

	private void onTickStart() {
		tickStartNanos = Almanac.config().isEnabled(Feature.TICK_LOGGER) ? System.nanoTime() : -1;
	}

	private void onTickEnd() {
		if (tickStartNanos < 0) {
			return;
		}
		AlmanacConfig.Debug settings = Almanac.config().debug();
		stats.record(System.nanoTime() - tickStartNanos, settings.tickSpikeMillis() * 1_000_000L);
		tickStartNanos = -1;

		if (stats.ticks() >= (long) settings.tickLogIntervalSeconds() * TICKS_PER_SECOND) {
			TickStats.Snapshot s = stats.snapshotAndReset();
			Almanac.LOGGER.info(String.format(Locale.ROOT,
					"Tick times over %d ticks: average %.2f ms, median %.1f ms, 99th percentile %.1f ms, worst %.2f ms, %d over %d ms",
					s.ticks(), s.averageMillis(), s.medianMillis(), s.p99Millis(), s.maxMillis(), s.spikes(),
					settings.tickSpikeMillis()));
		}
	}
}
