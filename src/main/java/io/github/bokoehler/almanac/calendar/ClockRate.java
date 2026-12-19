package io.github.bokoehler.almanac.calendar;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.config.Feature;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.clock.ClockInstance;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import org.jspecify.annotations.Nullable;

/**
 * The one place that sets the overworld clock's rate. It combines three things:
 * <ul>
 *   <li>the <b>base rate</b>: the speed of time someone chose with {@code /time rate} (or another mod),
 *   normally 1. A rate Almanac didn't set is taken as the new base, so {@code /time rate 2} makes time
 *   run twice as fast with the seasonal day length on top, and {@code /time rate 1} goes back to normal;</li>
 *   <li>the <b>seasonal day length</b> ({@link DayLength}): the day half runs slower in summer and the
 *   night half faster, and the other way round in winter;</li>
 *   <li><b>fast-forward</b>: while {@code /almanac fastforward} runs its rate is used as it is, so the
 *   time-lapse still lands exactly on the time of day it started from.</li>
 * </ul>
 * The rate changes twice a day (at 06:00 and 18:00 on the clock), through vanilla's clock manager, which
 * saves it and sends it to every player. The base rate is saved too, so a server that stops in the middle
 * of a fast-forward starts again at the normal speed.
 */
public final class ClockRate {
	/** The speed of time someone chose, and the rate Almanac last set (to tell its own changes from others'). */
	record State(float baseRate, float appliedRate) {
		static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.FLOAT.fieldOf("base_rate").forGetter(State::baseRate),
				Codec.FLOAT.fieldOf("applied_rate").forGetter(State::appliedRate)
		).apply(i, State::new));
	}

	static final AttachmentType<State> STATE = AttachmentRegistry.createPersistent(Almanac.id("clock_rate"), State.CODEC);

	/** The fast-forward rate while one runs. Only one server runs per game, like {@code FastForward}'s own state. */
	private static @Nullable Float fastForward;

	private ClockRate() {
	}

	/** Register after the calendar (so the day length follows today's date) and before {@link YearClock}. */
	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (fastForward == null) {
				apply(server);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> fastForward = null);
	}

	/** Runs the clock at {@code rate} until {@link #endFastForward}; applied at once. */
	public static void fastForward(MinecraftServer server, float rate) {
		fastForward = rate;
		apply(server);
	}

	/** Goes back to the base rate and the seasonal day length; applied at once. */
	public static void endFastForward(MinecraftServer server) {
		fastForward = null;
		apply(server);
	}

	/** The speed of time someone chose, without the seasonal day length (1 unless changed with {@code /time rate}). */
	public static float baseRate(MinecraftServer server) {
		State state = server.globalAttachments().getAttached(STATE);
		return state == null ? overworld(server).rate() : state.baseRate();
	}

	/** Today's daylight share, 0.5 if the seasonal day length is off. */
	public static double daylight(MinecraftServer server) {
		if (!Almanac.config().isEnabled(Feature.DAY_LENGTH)) {
			return 0.5;
		}
		return DayLength.daylight(AlmanacCalendar.today(server), Almanac.config().calendar().dayLengthStrength());
	}

	/** The rate the clock should have right now, leaving any fast-forward aside. */
	public static float seasonalRate(MinecraftServer server) {
		ClockInstance clock = overworld(server);
		return (float) (baseRate(server) * DayLength.rateFactor(daylight(server), clock.totalTicks()));
	}

	private static void apply(MinecraftServer server) {
		ServerClockManager clocks = server.clockManager();
		Holder<WorldClock> overworld = server.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
		ClockInstance clock = clocks.getInstance(overworld);
		float current = clock.rate();
		@Nullable State state = server.globalAttachments().getAttached(STATE);
		float base = state == null ? current : state.baseRate();

		if (state != null && fastForward == null && YearClockPosition.rateDiffers(current, state.appliedRate())) {
			base = current;
			Almanac.LOGGER.info("The overworld clock's rate was set to {} by a command or another mod; Almanac's seasonal day length now runs at that speed", current);
		}

		float wanted = fastForward != null
				? fastForward
				: (float) (base * DayLength.rateFactor(daylight(server), clock.totalTicks()));
		float applied = current;
		if (YearClockPosition.rateDiffers(current, wanted)) {
			clocks.setRate(overworld, wanted);
			applied = wanted;
		}
		State next = new State(base, applied);
		if (!next.equals(state)) {
			server.globalAttachments().setAttached(STATE, next);
		}
	}

	private static ClockInstance overworld(MinecraftServer server) {
		return server.clockManager().getInstance(server.registryAccess().getOrThrow(WorldClocks.OVERWORLD));
	}
}
