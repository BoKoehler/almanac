package io.github.bokoehler.almanac.calendar;

import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.config.Feature;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Almanac's own day counter. It never reads the season from world time: it adds one day whenever the
 * overworld clock crosses a day boundary going forward (see {@link DayCounter}).
 *
 * <p>The state is a server-wide Fabric data attachment, saved with the world and synced to every
 * client on join and on change. It changes at most once per in-game day, so syncing costs nothing.
 */
public final class AlmanacCalendar {
	public static final AttachmentType<CalendarState> STATE = AttachmentRegistry.create(
			Almanac.id("calendar"),
			builder -> builder
					.persistent(CalendarState.CODEC)
					.syncWith(CalendarState.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** Used before the server's calendar has reached a client. */
	private static final CalendarDate FALLBACK = new CalendarDate(0, CalendarDate.DEFAULT_DAYS_PER_SEASON);
	private static final CalendarState FALLBACK_STATE = new CalendarState(0, CalendarDate.DEFAULT_DAYS_PER_SEASON, 0);

	private AlmanacCalendar() {
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(AlmanacCalendar::onServerStarted);
		ServerTickEvents.END_SERVER_TICK.register(AlmanacCalendar::onServerTick);
	}

	/** Today's date. Works on both sides; on a client it is the date the server last synced. */
	public static CalendarDate today(Level level) {
		CalendarState state = level.globalAttachments().getAttached(STATE);
		return state == null ? FALLBACK : state.date();
	}

	/** The whole calendar state on either side; on a client the last synced one, or a fresh calendar before that. */
	public static CalendarState state(Level level) {
		if (!level.isClientSide() && level.getServer() != null) {
			return state(level.getServer());
		}
		CalendarState state = level.globalAttachments().getAttached(STATE);
		return state == null ? FALLBACK_STATE : state;
	}

	/** Today's date on the server. */
	public static CalendarDate today(MinecraftServer server) {
		return state(server).date();
	}

	/** Sets the date directly (used by {@code /almanac date}). */
	public static void setDate(MinecraftServer server, CalendarDate date) {
		CalendarState state = state(server);
		update(server, state, state.withDate(date.withDaysPerSeason(state.daysPerSeason())));
	}

	private static void onServerStarted(MinecraftServer server) {
		applySeasonLength(server);
		Almanac.LOGGER.info("Calendar: {}", describe(today(server)));
	}

	/**
	 * Brings the calendar to the configured season length, keeping the season and the share of it that
	 * has passed. Runs when the server starts and whenever the config changes while it runs.
	 */
	public static void applySeasonLength(MinecraftServer server) {
		CalendarState state = state(server);
		int configured = Almanac.config().calendar().daysPerSeason();
		if (state.daysPerSeason() != configured) {
			CalendarDate rescaled = state.date().withDaysPerSeason(configured);
			Almanac.LOGGER.info("Season length changed from {} to {} days; the date is now {}",
					state.daysPerSeason(), configured, describe(rescaled));
			update(server, state, state.withDate(rescaled));
		}
	}

	private static void onServerTick(MinecraftServer server) {
		CalendarState state = state(server);
		long clockDay = DayCounter.clockDay(server.overworld().getOverworldClockTime());
		if (clockDay == state.lastClockDay()) {
			return;
		}

		int days = DayCounter.daysToAdvance(state.lastClockDay(), clockDay);
		CalendarState next = state.withLastClockDay(clockDay).plusElapsedDays(days);
		if (Almanac.config().isEnabled(Feature.ADVANCE_SEASONS)) {
			next = next.withDate(state.date().plusDays(days));
		}
		update(server, state, next);
	}

	/** The saved state on the server, created on first use with day 0 starting at the current clock day. */
	public static CalendarState state(MinecraftServer server) {
		@Nullable CalendarState state = server.globalAttachments().getAttached(STATE);
		if (state == null) {
			long clockDay = DayCounter.clockDay(server.overworld().getOverworldClockTime());
			state = new CalendarState(0, Almanac.config().calendar().daysPerSeason(), clockDay);
			server.globalAttachments().setAttached(STATE, state);
		}
		return state;
	}

	private static void update(MinecraftServer server, CalendarState previous, CalendarState next) {
		if (next.equals(previous)) {
			return;
		}
		server.globalAttachments().setAttached(STATE, next);

		CalendarDate before = previous.date();
		CalendarDate after = next.date();
		if (before.season() != after.season() || before.year() != after.year()) {
			Almanac.LOGGER.info("{} has begun (year {})", after.season().englishName(), after.year());
		}
	}

	/** Plain English description for logs, such as "Early Spring, day 3 of 28, year 1". */
	public static String describe(CalendarDate date) {
		return date.subSeason().englishName() + " " + date.season().englishName()
				+ ", day " + date.dayOfSeason() + " of " + date.daysPerSeason()
				+ ", year " + date.year();
	}
}
