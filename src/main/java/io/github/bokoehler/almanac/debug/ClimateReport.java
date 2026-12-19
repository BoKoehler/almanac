package io.github.bokoehler.almanac.debug;

import io.github.bokoehler.almanac.calendar.AlmanacCalendar;
import io.github.bokoehler.almanac.calendar.CalendarDate;
import io.github.bokoehler.almanac.calendar.DayCounter;
import io.github.bokoehler.almanac.climate.ClimateBreakdown;
import io.github.bokoehler.almanac.climate.ClimateZone;
import io.github.bokoehler.almanac.climate.DiurnalCycle;
import io.github.bokoehler.almanac.climate.YearPersonality;
import io.github.bokoehler.almanac.climate.YearTrait;
import io.github.bokoehler.almanac.climate.YearVariation;
import io.github.bokoehler.almanac.content.AlmanacCommands;
import io.github.bokoehler.almanac.world.BiomeClimateTable;
import io.github.bokoehler.almanac.world.BiomeClimates;
import io.github.bokoehler.almanac.world.SeasonalPrecipitation;
import io.github.bokoehler.almanac.world.WorldClimate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The lines {@code /almanac here} prints: every input and part of the climate at one spot. */
public final class ClimateReport {
	private ClimateReport() {
	}

	public static List<Component> lines(ServerLevel level, BlockPos pos) {
		Holder<Biome> biome = level.getBiome(pos);
		ClimateBreakdown now = WorldClimate.breakdown(level, biome, pos.getY());
		ClimateBreakdown low = WorldClimate.breakdown(level, biome, pos.getY(), DiurnalCycle.COLDEST);
		ClimateBreakdown high = WorldClimate.breakdown(level, biome, pos.getY(), DiurnalCycle.WARMEST);
		CalendarDate date = AlmanacCalendar.today(level);
		long clock = level.getOverworldClockTime();
		YearVariation variation = WorldClimate.variation(level);
		BiomeClimateTable table = BiomeClimates.serverTable();
		boolean fromData = table != null && biome.unwrapKey().map(table.fromData()::contains).orElse(false);

		List<Component> lines = new ArrayList<>();
		lines.add(line("place", "Almanac at %s in %s: %s climate (%s)",
				pos.toShortString(),
				biome.unwrapKey().map(key -> key.identifier().toString()).orElse("?"),
				zoneName(now.profile().zone()),
				fromData
						? Component.translatableWithFallback("commands.almanac.biome.from_data", "from data files")
						: Component.translatableWithFallback("commands.almanac.biome.automatic", "worked out from the biome's data and tags")));
		lines.add(line("date", "%s · %s%% through the year · clock day %s, %s",
				AlmanacCommands.dateLine(date),
				Math.round(date.yearProgress(DayCounter.fractionOfDay(clock)) * 100),
				DayCounter.clockDay(clock),
				clockTime(clock)));
		lines.add(yearLine(variation, date.year(), now.yearFraction()));
		lines.add(line("temperature", "Temperature: %s °C now, %s to %s °C today",
				number(now.temperature()), number(low.temperature()), number(high.temperature())));
		lines.add(line("parts", "  = yearly mean %s, season %s, year %s, time of day %s, height %s",
				number(now.mean()), signed(now.seasonal()), signed(now.yearCharacter()),
				signed(now.timeOfDay()), signed(now.altitude())));
		lines.add(line("wetness", "Wetness: %s (yearly %s × season %s × year %s)",
				twoPlaces(now.moisture()), twoPlaces(now.profile().moisture()),
				twoPlaces(now.seasonalWetness()), twoPlaces(now.yearWetness())));
		lines.add(line("daylight", "Daylight: %s h · clouds %s%%",
				number(now.daylight() * 24.0), Math.round(now.cloudiness() * 100)));
		lines.add(precipitationLine(level, biome, pos));
		lines.add(WeatherReport.nowLine(level.getServer()));
		return lines;
	}

	/** What falls here when it rains, and why. */
	private static Component precipitationLine(ServerLevel level, Holder<Biome> biome, BlockPos pos) {
		Biome.Precipitation vanilla = biome.value().getPrecipitationAt(pos, level.getSeaLevel());
		Component vanillaName = precipitation(vanilla.name().toLowerCase(Locale.ROOT));
		if (!SeasonalPrecipitation.enabled(level)) {
			return line("precipitation.off", "When it rains: %s here (vanilla's; seasonal rain and snow is off)", vanillaName);
		}
		if (vanilla == Biome.Precipitation.NONE) {
			return line("precipitation.never", "When it rains: nothing falls here (this biome never gets rain)");
		}
		if (SeasonalPrecipitation.drySeason(level, biome)) {
			return line("precipitation.dry", "When it rains: nothing falls here (dry season)");
		}
		double temperature = SeasonalPrecipitation.temperature(level, biome, pos);
		Biome.Precipitation almanac = temperature < SeasonalPrecipitation.SNOW_BELOW ? Biome.Precipitation.SNOW : Biome.Precipitation.RAIN;
		return line("precipitation", "When it rains: %s here at %s °C (vanilla's fixed climate would give %s)",
				precipitation(almanac.name().toLowerCase(Locale.ROOT)), number(temperature), vanillaName);
	}

	private static Component yearLine(YearVariation variation, long year, double yearFraction) {
		if (variation.strength() == 0.0) {
			return line("year.off", "Year %s: years don't vary in this world", year);
		}
		YearPersonality personality = variation.personality(year);
		MutableComponent traits = Component.empty();
		if (personality.traits().isEmpty()) {
			traits.append(Component.translatableWithFallback("commands.almanac.here.year.ordinary", "an ordinary year"));
		} else {
			boolean first = true;
			for (YearTrait trait : personality.traits()) {
				if (!first) {
					traits.append(", ");
				}
				traits.append(traitName(trait));
				first = false;
			}
		}
		List<YearVariation.ActiveTrait> active = variation.activeTraits(year, yearFraction);
		if (active.isEmpty()) {
			return line("year", "Year %s: %s", year, traits);
		}
		MutableComponent now = Component.empty();
		for (int i = 0; i < active.size(); i++) {
			if (i > 0) {
				now.append(", ");
			}
			now.append(traitName(active.get(i).trait())).append(" " + Math.round(active.get(i).strength() * 100) + "%");
		}
		return line("year.active", "Year %s: %s · in effect now: %s", year, traits, now);
	}

	static Component line(String key, String english, Object... args) {
		return Component.translatableWithFallback("commands.almanac.here." + key, english, args);
	}

	private static Component zoneName(ClimateZone zone) {
		String id = zone.id();
		return Component.translatableWithFallback("almanac.zone." + id, Character.toUpperCase(id.charAt(0)) + id.substring(1));
	}

	private static Component traitName(YearTrait trait) {
		return Component.translatableWithFallback("almanac.trait." + trait.id(), trait.englishName().toLowerCase(Locale.ROOT));
	}

	static Component precipitation(String id) {
		return Component.translatableWithFallback("almanac.precipitation." + id, id);
	}

	/** Clock tick 0 is sunrise, 06:00. */
	static String clockTime(long clockTicks) {
		long tick = Math.floorMod(clockTicks, DayCounter.TICKS_PER_DAY);
		long hours = (tick / 1000 + 6) % 24;
		long minutes = tick % 1000 * 60 / 1000;
		return String.format(Locale.ROOT, "%02d:%02d", hours, minutes);
	}

	private static String number(double value) {
		return String.format(Locale.ROOT, "%.1f", value);
	}

	private static String signed(double value) {
		return String.format(Locale.ROOT, "%+.1f", value);
	}

	private static String twoPlaces(double value) {
		return String.format(Locale.ROOT, "%.2f", value);
	}
}
