package io.github.bokoehler.almanac.calendar;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The calendar as saved with the world and synced to every client.
 *
 * @param day           whole days since the calendar started (see {@link CalendarDate})
 * @param daysPerSeason season length in use, synced so clients compute the same dates as the server
 * @param lastClockDay  the overworld clock day seen last, used to detect day rollovers
 * @param elapsedDays   days that have passed since the calendar started: one per day rollover, even
 *                      when seasons don't advance, and never changed by setting the date. The weather
 *                      schedule and log count days with it, so setting the date never repeats or skips
 *                      weather. Older saves start it at {@code day}.
 */
public record CalendarState(long day, int daysPerSeason, long lastClockDay, long elapsedDays) {
	public static final Codec<CalendarState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.LONG.fieldOf("day").forGetter(CalendarState::day),
			Codec.INT.fieldOf("days_per_season").forGetter(CalendarState::daysPerSeason),
			Codec.LONG.fieldOf("last_clock_day").forGetter(CalendarState::lastClockDay),
			Codec.LONG.optionalFieldOf("elapsed_days", -1L).forGetter(CalendarState::elapsedDays)
	).apply(instance, CalendarState::new));

	public static final StreamCodec<ByteBuf, CalendarState> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_LONG, CalendarState::day,
			ByteBufCodecs.VAR_INT, CalendarState::daysPerSeason,
			ByteBufCodecs.VAR_LONG, CalendarState::lastClockDay,
			ByteBufCodecs.VAR_LONG, CalendarState::elapsedDays,
			CalendarState::new);

	/** Repairs out-of-range values from a damaged save instead of failing to load. */
	public CalendarState {
		day = Math.max(0, day);
		daysPerSeason = Math.clamp(daysPerSeason, CalendarDate.MIN_DAYS_PER_SEASON, CalendarDate.MAX_DAYS_PER_SEASON);
		if (elapsedDays < 0) {
			elapsedDays = day;
		}
	}

	/** A new calendar starting on {@code day}. */
	public CalendarState(long day, int daysPerSeason, long lastClockDay) {
		this(day, daysPerSeason, lastClockDay, day);
	}

	public CalendarDate date() {
		return new CalendarDate(day, daysPerSeason);
	}

	public CalendarState withDate(CalendarDate date) {
		return new CalendarState(date.day(), date.daysPerSeason(), lastClockDay, elapsedDays);
	}

	public CalendarState withLastClockDay(long clockDay) {
		return new CalendarState(day, daysPerSeason, clockDay, elapsedDays);
	}

	public CalendarState plusElapsedDays(long days) {
		return new CalendarState(day, daysPerSeason, lastClockDay, elapsedDays + days);
	}
}
