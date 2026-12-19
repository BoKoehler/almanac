package io.github.bokoehler.almanac.world;

import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.calendar.AlmanacCalendar;
import io.github.bokoehler.almanac.calendar.CalendarDate;
import io.github.bokoehler.almanac.calendar.CalendarState;
import io.github.bokoehler.almanac.calendar.DayCounter;
import io.github.bokoehler.almanac.climate.WeatherSchedule;
import io.github.bokoehler.almanac.climate.WeatherState;
import io.github.bokoehler.almanac.climate.Wind;
import io.github.bokoehler.almanac.config.Feature;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

/**
 * Almanac's weather plan for this world: the schedule fed with the world's climate settings, the date
 * and the config. The plan for a later day uses that day's date (or today's when seasons don't advance).
 */
public final class WeatherForecast {
	private WeatherForecast() {
	}

	public static WeatherSchedule schedule(MinecraftServer server) {
		return new WeatherSchedule(WorldClimate.settings(server).variation(), Almanac.config().weather().rainFrequency());
	}

	/** The planned weather of one slot of an elapsed day (today, a later day or an earlier one). */
	public static WeatherState planned(MinecraftServer server, long weatherDay, int slot) {
		CalendarState calendar = AlmanacCalendar.state(server);
		CalendarDate date = dateOf(calendar, weatherDay);
		return schedule(server).state(weatherDay, slot, date.year(), date.yearProgress(WeatherSchedule.slotMiddle(slot)));
	}

	/**
	 * The date on an elapsed day, counted from today. Exact for later days; for earlier days it ignores
	 * any {@code /almanac date} change made since, which only matters for debugging.
	 */
	public static CalendarDate dateOf(CalendarState calendar, long weatherDay) {
		CalendarDate today = calendar.date();
		if (!Almanac.config().isEnabled(Feature.ADVANCE_SEASONS)) {
			return today;
		}
		return today.plusDays(weatherDay - calendar.elapsedDays());
	}

	/**
	 * The wind right now, on either side. It follows the weather the level shows, so a {@code /weather}
	 * storm is windy too.
	 */
	public static Wind wind(Level level) {
		CalendarState calendar = AlmanacCalendar.state(level);
		double dayFraction = DayCounter.fractionOfDay(level.getOverworldClockTime());
		WeatherState state = level.isThundering() ? WeatherState.THUNDER
				: level.isRaining() ? WeatherState.RAIN : WeatherState.CLEAR;
		double yearFraction = calendar.date().yearProgress(dayFraction);
		// The wind needs only the climate seed, which clients have too.
		WeatherSchedule schedule = new WeatherSchedule(WorldClimate.variation(level), 1.0);
		return schedule.wind(calendar.elapsedDays(), dayFraction, yearFraction, state);
	}
}
