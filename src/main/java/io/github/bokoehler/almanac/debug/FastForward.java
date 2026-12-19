package io.github.bokoehler.almanac.debug;

import com.mojang.serialization.Codec;
import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.calendar.AlmanacCalendar;
import io.github.bokoehler.almanac.calendar.ClockRate;
import io.github.bokoehler.almanac.content.AlmanacCommands;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.gamerules.GameRules;
import org.jspecify.annotations.Nullable;

/**
 * {@code /almanac fastforward}: a time-lapse. It speeds up the overworld clock (vanilla's own clock
 * rate, the same as {@code /time rate}, set through {@link ClockRate}), so the sun races across the sky
 * on every client, every day rollover still happens one at a time, and the calendar counts each day.
 * When the target is reached the clock stops at the same time of day it started from and goes back to
 * its normal speed, with the seasonal day length.
 *
 * <p>Only the clock speeds up: crops, mobs and random ticks run at normal speed. Systems that depend
 * on elapsed days catch up as they would after any time skip. For a full-speed simulation of
 * everything, vanilla's {@code /tick sprint} still works.
 */
public final class FastForward {
	public static final int MAX_DAYS = 1_000;

	/**
	 * The clock rate to go back to, saved by versions before the clock-rate controller (task 7). Only
	 * read now, to recover a world that stopped mid fast-forward with one of those.
	 */
	private static final AttachmentType<Float> PREVIOUS_RATE = AttachmentRegistry.createPersistent(
			Almanac.id("fast_forward_previous_rate"), Codec.FLOAT);

	private static @Nullable Run run;

	private record Run(long targetTicks, int days, float rate, CommandSourceStack source,
			@Nullable ServerPlayer player, int[] shownDays) {
	}

	public enum Start { STARTED, ALREADY_RUNNING, TIME_FROZEN }

	private FastForward() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(FastForward::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> finish(server, false));
		ServerLifecycleEvents.SERVER_STARTED.register(FastForward::recover);
	}

	public static boolean isRunning() {
		return run != null;
	}

	public static Start start(CommandSourceStack source, int days, double secondsPerDay) {
		MinecraftServer server = source.getServer();
		if (run != null) {
			return Start.ALREADY_RUNNING;
		}
		if (!server.overworld().getGameRules().get(GameRules.ADVANCE_TIME)) {
			return Start.TIME_FROZEN;
		}
		ServerClockManager clocks = server.clockManager();
		Holder<WorldClock> overworld = overworldClock(server);
		ServerClockManager.ServerClockInstance clock = clocks.getInstance(overworld);
		float rate = FastForwardSpeed.rate(secondsPerDay);
		long target = clock.totalTicks() + days * FastForwardSpeed.TICKS_PER_DAY;

		ClockRate.fastForward(server, FastForwardSpeed.stepRate(target - clock.totalTicks(), rate));
		run = new Run(target, days, rate, source, source.getPlayer(), new int[] {0});
		Almanac.LOGGER.info("Fast-forward started: {} days at {} clock ticks per tick, from {}",
				days, rate, AlmanacCalendar.describe(AlmanacCalendar.today(server)));
		return Start.STARTED;
	}

	/** Stops a running fast-forward where it is. Returns false if none was running. */
	public static boolean stop(MinecraftServer server) {
		return finish(server, false);
	}

	private static void tick(MinecraftServer server) {
		Run current = run;
		if (current == null) {
			return;
		}
		ServerClockManager clocks = server.clockManager();
		Holder<WorldClock> overworld = overworldClock(server);
		ServerClockManager.ServerClockInstance clock = clocks.getInstance(overworld);
		long remaining = current.targetTicks() - clock.totalTicks();
		if (remaining <= 0) {
			finish(server, true);
			return;
		}
		float step = FastForwardSpeed.stepRate(remaining, current.rate());
		if (step != clock.rate()) {
			ClockRate.fastForward(server, step);
		}
		int done = FastForwardSpeed.daysDone(current.days(), remaining);
		if (done != current.shownDays()[0]) {
			current.shownDays()[0] = done;
			ServerPlayer player = current.player();
			if (player != null && !player.hasDisconnected()) {
				player.sendOverlayMessage(Component.translatableWithFallback("commands.almanac.fastforward.progress",
						"Fast-forward: %s of %s days · %s", done, current.days(),
						AlmanacCommands.dateLine(AlmanacCalendar.today(server))));
			}
		}
	}

	private static boolean finish(MinecraftServer server, boolean completed) {
		Run current = run;
		if (current == null) {
			return false;
		}
		run = null;
		ClockRate.endFastForward(server);
		Component date = AlmanacCommands.dateLine(AlmanacCalendar.today(server));
		if (completed) {
			current.source().sendSuccess(() -> Component.translatableWithFallback("commands.almanac.fastforward.done",
					"Fast-forwarded %s days. The date is now %s", current.days(), date), true);
		}
		Almanac.LOGGER.info("Fast-forward {}: now {}", completed ? "finished" : "stopped",
				AlmanacCalendar.describe(AlmanacCalendar.today(server)));
		return true;
	}

	/**
	 * A fast-forward that was running when the server crashed under an older version: put the clock back
	 * to its old speed. (Now {@link ClockRate} keeps the base rate, so a restart goes back to it anyway.)
	 */
	private static void recover(MinecraftServer server) {
		Float previous = server.globalAttachments().getAttached(PREVIOUS_RATE);
		if (previous != null) {
			server.clockManager().setRate(overworldClock(server), previous);
			server.globalAttachments().removeAttached(PREVIOUS_RATE);
			Almanac.LOGGER.warn("A fast-forward was still running when the server last stopped; the overworld clock is back to rate {}", previous);
		}
	}

	private static Holder<WorldClock> overworldClock(MinecraftServer server) {
		return server.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
	}
}
