package io.github.bokoehler.almanac.world;

import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.calendar.AlmanacCalendar;
import io.github.bokoehler.almanac.calendar.DayCounter;
import io.github.bokoehler.almanac.climate.WeatherRecord;
import io.github.bokoehler.almanac.climate.WeatherSchedule;
import io.github.bokoehler.almanac.climate.WeatherState;
import io.github.bokoehler.almanac.config.Feature;
import io.github.bokoehler.almanac.world.WeatherTakeover.Observed;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.saveddata.WeatherData;
import org.jspecify.annotations.Nullable;

/**
 * Makes vanilla's weather follow Almanac's plan, and logs what actually happened (see the design's
 * review decision #1).
 *
 * <p>Each time a slot of the day begins, Almanac sets vanilla's weather the way {@code /weather} does,
 * with timers that last until the planned weather changes, so vanilla's own random cycle never gets a
 * turn. It watches vanilla's weather timers every tick: they only ever count down, so any other change
 * means something else ({@code /weather}, sleeping, another mod) took over. Almanac then steps back
 * until that change runs out, as a {@link WeatherHold} saved with the world. The
 * {@code advance_weather} game rule turns all of this off, as it does vanilla's cycle.
 *
 * <p>The cost is a few field reads per tick, plus a schedule lookup (under a microsecond) four times a
 * day. Everything runs on the server thread.
 */
public final class WeatherAuthority {
	public static final AttachmentType<WeatherLog> LOG = AttachmentRegistry.create(
			Almanac.id("weather_log"), builder -> builder.persistent(WeatherLog.CODEC));
	public static final AttachmentType<WeatherHold> HOLD = AttachmentRegistry.create(
			Almanac.id("weather_hold"), builder -> builder.persistent(WeatherHold.CODEC));

	/** How far ahead to look for the end of a run of identical slots: two days. */
	private static final int MAX_LOOKAHEAD_SLOTS = 8;

	private static @Nullable WeatherAuthority instance;

	private final MinecraftServer server;
	private @Nullable Observed last;
	private boolean driving;
	private long appliedDay = Long.MIN_VALUE;
	private int appliedSlot = -1;
	private @Nullable WeatherState applied;

	private final WeatherRecord.Tally tally = new WeatherRecord.Tally();
	private long tallyDay = Long.MIN_VALUE;
	private int tallySlot = -1;
	private int dayBase;

	private WeatherAuthority(MinecraftServer server) {
		this.server = server;
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> instance = new WeatherAuthority(server));
		// Registered after the calendar, so a day rollover is counted before this tick reads the day.
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			WeatherAuthority authority = instance;
			if (authority != null && authority.server == server) {
				authority.tick();
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			WeatherAuthority authority = instance;
			if (authority != null && authority.server == server) {
				authority.writeLog();
			}
			instance = null;
		});
	}

	/** The weather log as saved, plus the part of today counted since the last save. */
	public static WeatherLog log(MinecraftServer server) {
		WeatherAuthority authority = instance;
		if (authority != null && authority.server == server) {
			return authority.currentLog();
		}
		return savedLog(server);
	}

	/** What Almanac is waiting for before it drives the weather again, or {@code null} when it is driving. */
	public static @Nullable WeatherHold hold(MinecraftServer server) {
		return server.globalAttachments().getAttached(HOLD);
	}

	private void tick() {
		WeatherData data = server.getWeatherData();
		long day = AlmanacCalendar.state(server).elapsedDays();
		long clock = server.overworld().getOverworldClockTime();
		int slot = WeatherSchedule.slot(DayCounter.fractionOfDay(clock));
		Observed now = Observed.of(data);

		boolean enabled = Almanac.config().isEnabled(Feature.WEATHER_SCHEDULE);
		boolean advancing = server.overworld().getGameRules().get(GameRules.ADVANCE_WEATHER);
		if (!enabled || !advancing) {
			driving = false;
			record(day, slot, now.state(), WeatherRecord.NOT_DRIVEN);
			last = now;
			return;
		}

		int flags = 0;
		WeatherHold hold = hold(server);
		if (!driving) {
			// Starting up, or taking over again after the feature or game rule was off. A hold saved
			// before a restart still stands.
			driving = true;
			if (hold == null) {
				apply(day, slot, clock);
			}
		} else if (WeatherTakeover.changedByOthers(last, now)) {
			setHold(WeatherTakeover.holdFor(now, day, slot));
			flags |= WeatherRecord.OVERRIDDEN;
		} else if (hold != null) {
			if (WeatherTakeover.ended(hold, now, day, slot)) {
				setHold(null);
				apply(day, slot, clock);
			}
		} else if (day != appliedDay || slot != appliedSlot || WeatherTakeover.timerLow(applied, now)) {
			apply(day, slot, clock);
		}

		now = Observed.of(data);
		record(day, slot, now.state(), flags);
		last = now;
	}

	/** Sets vanilla's weather to the plan for this slot, with timers that last until the plan changes. */
	private void apply(long day, int slot, long clock) {
		WeatherState state = WeatherForecast.planned(server, day, slot);
		long clockLeft = (slot + 1) * WeatherSchedule.TICKS_PER_SLOT - Math.floorMod(clock, DayCounter.TICKS_PER_DAY);
		long nextDay = day;
		int nextSlot = slot;
		for (int i = 0; i < MAX_LOOKAHEAD_SLOTS; i++) {
			if (++nextSlot == WeatherSchedule.SLOTS_PER_DAY) {
				nextSlot = 0;
				nextDay++;
			}
			if (WeatherForecast.planned(server, nextDay, nextSlot) != state) {
				break;
			}
			clockLeft += WeatherSchedule.TICKS_PER_SLOT;
		}
		int duration = WeatherTakeover.duration(clockLeft, clockRate());
		switch (state) {
			case CLEAR -> server.setWeatherParameters(duration, 0, false, false);
			case RAIN -> server.setWeatherParameters(0, duration, true, false);
			case THUNDER -> server.setWeatherParameters(0, duration, true, true);
		}
		appliedDay = day;
		appliedSlot = slot;
		applied = state;
	}

	private float clockRate() {
		return server.clockManager().getInstance(server.registryAccess().getOrThrow(WorldClocks.OVERWORLD)).rate();
	}

	private void setHold(@Nullable WeatherHold hold) {
		if (hold == null) {
			server.globalAttachments().removeAttached(HOLD);
		} else {
			server.globalAttachments().setAttached(HOLD, hold);
		}
	}

	// ---- The log ----

	private void record(long day, int slot, WeatherState state, int flags) {
		if (day != tallyDay) {
			writeLog();
			tally.clear();
			tallyDay = day;
			// After a restart today's record is already in the log: count on top of it.
			dayBase = savedLog(server).get(day);
		} else if (slot != tallySlot) {
			writeLog();
		}
		tallySlot = slot;
		tally.add(slot, state);
		tally.flag(flags);
	}

	private void writeLog() {
		if (tallyDay == Long.MIN_VALUE || tally.isEmpty()) {
			return;
		}
		WeatherLog log = currentLog();
		if (!log.equals(savedLog(server))) {
			server.globalAttachments().setAttached(LOG, log);
		}
	}

	private WeatherLog currentLog() {
		WeatherLog saved = savedLog(server);
		if (tallyDay == Long.MIN_VALUE || tally.isEmpty()) {
			return saved;
		}
		return saved.with(tallyDay, tally.writeOver(dayBase));
	}

	private static WeatherLog savedLog(MinecraftServer server) {
		WeatherLog log = server.globalAttachments().getAttached(LOG);
		return log == null ? WeatherLog.EMPTY : log;
	}
}
