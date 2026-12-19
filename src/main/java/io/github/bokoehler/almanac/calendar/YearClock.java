package io.github.bokoehler.almanac.calendar;

import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.config.Feature;
import io.github.bokoehler.almanac.world.WorldClimate;
import java.util.Optional;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.clock.ClockInstance;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;

/**
 * Keeps the {@code almanac:year} world clock in step with Almanac's calendar, so timelines on that clock
 * (the year timeline, and any a datapack adds) follow the seasons.
 *
 * <p>The clock counts a standard 112-day year ({@link YearClockPosition}). Between day rollovers it runs
 * by itself at the overworld clock's rate times the season-length scale, so it needs no attention; it is
 * reset only when the two part ways: a new day by sleeping or {@code /time}, {@code /almanac date}, a
 * new season length or {@code /time of almanac:year}. A frozen date ({@code calendar.advance_seasons}
 * off) or a paused overworld clock pauses it. Every change goes through the vanilla clock manager, which
 * saves it and sends it to every player, so clients need nothing extra.
 */
public final class YearClock {
	public static final ResourceKey<WorldClock> KEY = ResourceKey.create(Registries.WORLD_CLOCK, Almanac.id("year"));

	private YearClock() {
	}

	/** Register after anything that changes the overworld clock's rate in the same tick (fast-forward). */
	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(YearClock::onServerTick);
	}

	/** The year clock, or empty if a datapack removed it. */
	public static Optional<Holder.Reference<WorldClock>> holder(MinecraftServer server) {
		return server.registryAccess().lookupOrThrow(Registries.WORLD_CLOCK).get(KEY);
	}

	private static void onServerTick(MinecraftServer server) {
		if (!WorldClimate.settings(server).yearTimeline()) {
			return;
		}
		Optional<Holder.Reference<WorldClock>> year = holder(server);
		if (year.isEmpty()) {
			return;
		}
		follow(server, year.get());
	}

	/** One step: match the year clock's pause state, rate and reading to the calendar and the overworld clock. */
	static void follow(MinecraftServer server, Holder<WorldClock> year) {
		ServerClockManager clocks = server.clockManager();
		ClockInstance overworld = clocks.getInstance(server.registryAccess().getOrThrow(WorldClocks.OVERWORLD));
		ClockInstance yearClock = clocks.getInstance(year);
		CalendarDate date = AlmanacCalendar.today(server);
		int daysPerYear = date.daysPerYear();
		boolean frozen = !Almanac.config().isEnabled(Feature.ADVANCE_SEASONS);

		boolean paused = frozen || overworld.isPaused();
		if (yearClock.isPaused() != paused) {
			clocks.setPaused(year, paused);
		}

		float rate = YearClockPosition.rate(overworld.rate(), daysPerYear);
		if (YearClockPosition.rateDiffers(yearClock.rate(), rate)) {
			clocks.setRate(year, rate);
		}

		long target = frozen
				? YearClockPosition.frozenTarget(date.day(), daysPerYear)
				: YearClockPosition.target(date.day(), Math.floorMod(overworld.totalTicks(), DayCounter.TICKS_PER_DAY), daysPerYear);
		if (YearClockPosition.needsReset(yearClock.totalTicks(), target, rate)) {
			clocks.setTotalTicks(year, target);
		}
	}
}
