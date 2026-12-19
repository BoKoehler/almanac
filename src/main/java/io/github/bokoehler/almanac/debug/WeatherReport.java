package io.github.bokoehler.almanac.debug;

import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.calendar.AlmanacCalendar;
import io.github.bokoehler.almanac.calendar.DayCounter;
import io.github.bokoehler.almanac.climate.WeatherRecord;
import io.github.bokoehler.almanac.climate.WeatherSchedule;
import io.github.bokoehler.almanac.climate.WeatherState;
import io.github.bokoehler.almanac.climate.Wind;
import io.github.bokoehler.almanac.config.Feature;
import io.github.bokoehler.almanac.world.WeatherAuthority;
import io.github.bokoehler.almanac.world.WeatherForecast;
import io.github.bokoehler.almanac.world.WeatherHold;
import io.github.bokoehler.almanac.world.WeatherLog;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.gamerules.GameRules;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** The weather lines of {@code /almanac here} and {@code /almanac weather}. */
public final class WeatherReport {
	private static final String[] SLOT_NAMES = {"morning", "afternoon", "evening", "night"};
	private static final int RECENT_DAYS = 28;

	private WeatherReport() {
	}

	/** "Weather: rain (planned: rain; Almanac is in charge) · wind from the W, breezy". */
	public static Component nowLine(MinecraftServer server) {
		ServerLevel overworld = server.overworld();
		long day = AlmanacCalendar.state(server).elapsedDays();
		int slot = WeatherSchedule.slot(DayCounter.fractionOfDay(overworld.getOverworldClockTime()));
		WeatherState actual = overworld.getWeatherData().isRaining()
				? (overworld.getWeatherData().isThundering() ? WeatherState.THUNDER : WeatherState.RAIN)
				: WeatherState.CLEAR;
		Wind wind = WeatherForecast.wind(overworld);
		return ClimateReport.line("weather", "Weather: %s (planned: %s; %s) · wind from the %s, %s",
				state(actual), state(WeatherForecast.planned(server, day, slot)), status(server),
				Component.translatableWithFallback("almanac.direction." + wind.compassPoint(), wind.compassPoint().toUpperCase(java.util.Locale.ROOT)),
				Component.translatableWithFallback("almanac.wind." + wind.force().id(), wind.force().id()));
	}

	/** Everything {@code /almanac weather} prints: now, today planned and so far, three days ahead, and the log. */
	public static List<Component> lines(MinecraftServer server) {
		long today = AlmanacCalendar.state(server).elapsedDays();
		WeatherLog log = WeatherAuthority.log(server);
		List<Component> lines = new ArrayList<>();
		lines.add(nowLine(server));
		lines.add(line("planned", "Planned today (day %s): %s", today, plannedDay(server, today)));
		lines.add(line("logged", "Logged today: %s", loggedDay(log.get(today))));
		for (int ahead = 1; ahead <= 3; ahead++) {
			lines.add(line("ahead", "In %s day(s): %s", ahead, plannedDay(server, today + ahead)));
		}

		int wet = 0;
		int overridden = 0;
		int known = 0;
		for (long day = today - RECENT_DAYS; day < today; day++) {
			if (!log.contains(day)) {
				continue;
			}
			int record = log.get(day);
			known++;
			if (WeatherRecord.precipitatingSlots(record) > 0) {
				wet++;
			}
			if (WeatherRecord.has(record, WeatherRecord.OVERRIDDEN)) {
				overridden++;
			}
		}
		lines.add(line("log", "Log: %s days kept · past %s days: %s with rain or snow, %s changed by /weather or sleep",
				log.size(), known, wet, overridden));
		return lines;
	}

	private static Component status(MinecraftServer server) {
		if (!Almanac.config().isEnabled(Feature.WEATHER_SCHEDULE)) {
			return line("status.off", "off in the config, vanilla's random weather");
		}
		if (!server.overworld().getGameRules().get(GameRules.ADVANCE_WEATHER)) {
			return line("status.game_rule", "paused by the advance_weather game rule");
		}
		@Nullable WeatherHold hold = WeatherAuthority.hold(server);
		if (hold == null) {
			return line("status.driving", "Almanac is in charge");
		}
		return switch (hold.until()) {
			case CLEAR_TIMER_ENDS -> line("status.hold_clear", "waiting for a /weather clear spell to end");
			case RAIN_TIMER_ENDS -> line("status.hold_rain", "waiting for /weather rain to end");
			case SLOT_ENDS -> line("status.hold_slot", "waiting until this part of the day ends");
		};
	}

	private static Component plannedDay(MinecraftServer server, long day) {
		MutableComponent slots = Component.empty();
		for (int slot = 0; slot < WeatherSchedule.SLOTS_PER_DAY; slot++) {
			appendSlot(slots, slot, state(WeatherForecast.planned(server, day, slot)));
		}
		return slots;
	}

	private static Component loggedDay(int record) {
		MutableComponent slots = Component.empty();
		for (int slot = 0; slot < WeatherSchedule.SLOTS_PER_DAY; slot++) {
			appendSlot(slots, slot, state(WeatherRecord.slot(record, slot)));
		}
		return slots;
	}

	private static void appendSlot(MutableComponent slots, int slot, Component state) {
		if (slot > 0) {
			slots.append(", ");
		}
		String name = SLOT_NAMES[slot];
		slots.append(Component.translatableWithFallback("almanac.slot." + name, name)).append(" ").append(state);
	}

	static Component state(@Nullable WeatherState state) {
		String id = state == null ? "unknown" : state.id();
		return Component.translatableWithFallback("almanac.weather." + id, state == null ? "-" : id);
	}

	private static Component line(String key, String english, Object... args) {
		return Component.translatableWithFallback("commands.almanac.weather." + key, english, args);
	}
}
