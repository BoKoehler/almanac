package io.github.bokoehler.almanac.world;

import io.github.bokoehler.almanac.climate.WeatherState;
import net.minecraft.world.level.saveddata.WeatherData;
import org.jspecify.annotations.Nullable;

/**
 * The rules {@link WeatherAuthority} uses to tell its own changes to vanilla's weather from anyone
 * else's, and how long to step back. Kept apart so they can be unit tested.
 */
final class WeatherTakeover {
	/** Vanilla counts its timers down once per tick in every level with weather; allow for a few such levels. */
	static final int NATURAL_STEP = 64;
	/** Timers this low are topped up, so vanilla never flips the weather itself while Almanac drives it. */
	static final int REFRESH_BELOW = 20;
	/** Extra ticks on every timer, so the next slot always arrives before the timer runs out. */
	static final int MARGIN = 100;
	private static final int MAX_DURATION = 1_000_000;

	private WeatherTakeover() {
	}

	/** Server ticks for {@code clockTicks} of the overworld clock at its current rate, plus a margin. */
	static int duration(long clockTicks, float rate) {
		double ticks = rate > 0.0F ? Math.ceil(clockTicks / (double) rate) : clockTicks;
		return (int) Math.clamp((long) ticks + MARGIN, REFRESH_BELOW + 1L, MAX_DURATION);
	}

	/** Whether the timer of the weather Almanac set is about to run out (for example after the clock slowed down). */
	static boolean timerLow(@Nullable WeatherState applied, Observed now) {
		if (applied == WeatherState.CLEAR) {
			return now.clearTime() < REFRESH_BELOW;
		}
		return now.rainTime() < REFRESH_BELOW || now.thunderTime() < REFRESH_BELOW;
	}

	/**
	 * Whether something other than vanilla's countdown changed the weather between two ticks. Vanilla only
	 * counts its timers down (and keeps the rain and thunder timers at 0 or 1 while a clear spell runs),
	 * and Almanac tops them up before they run out, so anything else came from outside.
	 */
	static boolean changedByOthers(@Nullable Observed before, Observed after) {
		if (before == null) {
			return false;
		}
		if (before.raining() != after.raining() || before.thundering() != after.thundering()) {
			return true;
		}
		return !countedDown(before.clearTime(), after.clearTime(), false)
				|| !countedDown(before.rainTime(), after.rainTime(), true)
				|| !countedDown(before.thunderTime(), after.thunderTime(), true);
	}

	private static boolean countedDown(int before, int after, boolean heldAtZeroOrOne) {
		if (after <= before && after >= before - NATURAL_STEP) {
			return true;
		}
		return heldAtZeroOrOne && before <= 1 && after <= 1;
	}

	/** How long to stay out of the way of a change someone else made. */
	static WeatherHold holdFor(Observed now, long day, int slot) {
		if (now.clearTime() > 0) {
			return new WeatherHold(WeatherHold.Until.CLEAR_TIMER_ENDS, 0, 0);
		}
		if (now.raining() && now.rainTime() > 0) {
			return new WeatherHold(WeatherHold.Until.RAIN_TIMER_ENDS, 0, 0);
		}
		// Sleeping through rain clears it with no timer: keep the morning dry.
		return new WeatherHold(WeatherHold.Until.SLOT_ENDS, day, slot);
	}

	static boolean ended(WeatherHold hold, Observed now, long day, int slot) {
		return switch (hold.until()) {
			case CLEAR_TIMER_ENDS -> now.clearTime() <= NATURAL_STEP;
			case RAIN_TIMER_ENDS -> !now.raining() || now.rainTime() <= NATURAL_STEP;
			case SLOT_ENDS -> day != hold.day() || slot != hold.slot();
		};
	}

	/** Vanilla's weather state in one tick. */
	record Observed(int clearTime, int rainTime, int thunderTime, boolean raining, boolean thundering) {
		static Observed of(WeatherData data) {
			return new Observed(data.getClearWeatherTime(), data.getRainTime(), data.getThunderTime(),
					data.isRaining(), data.isThundering());
		}

		WeatherState state() {
			return raining ? (thundering ? WeatherState.THUNDER : WeatherState.RAIN) : WeatherState.CLEAR;
		}
	}
}
