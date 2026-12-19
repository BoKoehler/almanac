package io.github.bokoehler.almanac.client;

import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.calendar.AlmanacCalendar;
import io.github.bokoehler.almanac.calendar.CalendarDate;
import io.github.bokoehler.almanac.climate.ClimateBreakdown;
import io.github.bokoehler.almanac.climate.TintSeason;
import io.github.bokoehler.almanac.climate.Wind;
import io.github.bokoehler.almanac.climate.YearTrait;
import io.github.bokoehler.almanac.climate.YearVariation;
import io.github.bokoehler.almanac.world.WeatherForecast;
import io.github.bokoehler.almanac.world.WorldClimate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Almanac's lines on the F3 screen. Like every vanilla entry added after the defaults, they start off:
 * switch them on in the debug options screen (F3 + F6), search "almanac". Both read only the client's
 * synced state, so they show exactly what the client will use for rain, snow and colours.
 */
final class AlmanacDebugEntries {
	static final Identifier CALENDAR = Almanac.id("almanac_calendar");
	static final Identifier CLIMATE = Almanac.id("almanac_climate");

	private AlmanacDebugEntries() {
	}

	static void register() {
		DebugScreenEntries.register(CALENDAR, new CalendarEntry());
		DebugScreenEntries.register(CLIMATE, new ClimateEntry());
	}

	/** "Almanac: Mid Summer, day 10 of 28, year 2 (hot summer, warm autumn)". */
	private static final class CalendarEntry implements DebugScreenEntry {
		@Override
		public void display(DebugScreenDisplayer displayer, @Nullable Level serverOrClientLevel,
				@Nullable LevelChunk clientChunk, @Nullable LevelChunk serverChunk) {
			ClientLevel level = Minecraft.getInstance().level;
			if (level == null) {
				return;
			}
			CalendarDate date = AlmanacCalendar.today(level);
			YearVariation variation = WorldClimate.variation(level);
			String traits = variation.strength() == 0.0 ? "" : variation.personality(date.year()).traits().stream()
					.map(YearTrait::englishName).map(name -> name.toLowerCase(Locale.ROOT)).collect(Collectors.joining(", "));
			displayer.addLine("Almanac: " + AlmanacCalendar.describe(date) + (traits.isEmpty() ? "" : " (" + traits + ")"));
		}
	}

	/**
	 * Temperature, wetness and daylight where the camera is, the parts the temperature is made of, and the
	 * weather: what falls here when it rains (as drawn) and the wind.
	 */
	private static final class ClimateEntry implements DebugScreenEntry {
		@Override
		public void display(DebugScreenDisplayer displayer, @Nullable Level serverOrClientLevel,
				@Nullable LevelChunk clientChunk, @Nullable LevelChunk serverChunk) {
			Minecraft minecraft = Minecraft.getInstance();
			ClientLevel level = minecraft.level;
			Entity camera = minecraft.getCameraEntity();
			if (level == null || camera == null || clientChunk == null) {
				return;
			}
			ClimateBreakdown climate = WorldClimate.breakdown(level, camera.blockPosition());
			displayer.addLine(String.format(Locale.ROOT, "Climate: %.1f °C (day mean %.1f), %s, wetness %.2f, daylight %.1f h",
					climate.temperature(), climate.dailyMean(), climate.profile().zone().id(), climate.moisture(),
					climate.daylight() * 24.0));
			displayer.addLine(String.format(Locale.ROOT, "Climate parts: mean %.1f, season %+.1f, year %+.1f, hour %+.1f, height %+.1f",
					climate.mean(), climate.seasonal(), climate.yearCharacter(), climate.timeOfDay(), climate.altitude()));
			String weather = level.isThundering() ? "thunder" : level.isRaining() ? "rain" : "clear";
			String falls = level.getPrecipitationAt(camera.blockPosition()).name().toLowerCase(Locale.ROOT);
			Wind wind = WeatherForecast.wind(level);
			displayer.addLine(String.format(Locale.ROOT, "Weather: %s, when it rains here: %s · wind from %s, %s (%.2f)",
					weather, falls, wind.compassPoint().toUpperCase(Locale.ROOT), wind.force().id(), wind.strength()));
			TintSeason colours = SeasonalColors.palette().season(level.getBiome(camera.blockPosition()));
			if (colours != null) {
				CalendarDate paletteDate = SeasonalColors.palette().date();
				displayer.addLine(String.format(Locale.ROOT, "Colours: warmth %.2f %s, dormancy %.2f, wet %+.2f, frost %.2f (day %d)",
						colours.warmth(), colours.cooling() >= 0.5 ? "cooling" : "warming", colours.deciduous(), colours.wetness(),
						colours.frost(), paletteDate == null ? 0 : paletteDate.dayOfYear() + 1));
			}
		}
	}
}
