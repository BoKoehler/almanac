package io.github.bokoehler.almanac;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.bokoehler.almanac.calendar.Season;
import io.github.bokoehler.almanac.calendar.SubSeason;
import io.github.bokoehler.almanac.climate.ClimateZone;
import io.github.bokoehler.almanac.climate.WeatherState;
import io.github.bokoehler.almanac.climate.Wind;
import io.github.bokoehler.almanac.climate.YearTrait;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Every message the mod can show has an entry in {@code en_us.json}, so translators see all of them. */
class LanguageFileTest {
	private static final Path LANG = Path.of("src/main/resources/assets/almanac/lang/en_us.json");
	private static final Pattern LITERAL_KEY = Pattern.compile("translatableWithFallback\\(\\s*\"([a-z0-9_.]+)\"");
	/** {@code line("key", ...)} in a report class, but not {@code ClimateReport.line(...)} called from another one. */
	private static final Pattern REPORT_LINE = Pattern.compile("(?<![.\\w])line\\(\"([a-z0-9_.]+)\"");

	@Test
	void everyKeyInTheCodeIsInTheLanguageFile() throws IOException {
		JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
		List<String> missing = new ArrayList<>();
		try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
			for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
				String source = Files.readString(file);
				Matcher literal = LITERAL_KEY.matcher(source);
				while (literal.find()) {
					if (!literal.group(1).endsWith(".")) { // "almanac.zone." + id: checked below, per enum value
						check(lang, literal.group(1), missing);
					}
				}
				String prefix = file.endsWith("ClimateReport.java") ? "commands.almanac.here."
						: file.endsWith("WeatherReport.java") ? "commands.almanac.weather." : null;
				if (prefix != null) {
					Matcher line = REPORT_LINE.matcher(source);
					while (line.find()) {
						check(lang, prefix + line.group(1), missing);
					}
				}
			}
		}
		for (Season season : Season.values()) {
			check(lang, "almanac.season." + season.id(), missing);
		}
		for (SubSeason part : SubSeason.values()) {
			check(lang, "almanac.subseason." + part.id(), missing);
		}
		for (ClimateZone zone : ClimateZone.values()) {
			check(lang, "almanac.zone." + zone.id(), missing);
		}
		for (YearTrait trait : YearTrait.values()) {
			check(lang, "almanac.trait." + trait.id(), missing);
		}
		for (String precipitation : List.of("rain", "snow", "none")) {
			check(lang, "almanac.precipitation." + precipitation, missing);
		}
		check(lang, "commands.almanac.here.weather", missing);
		for (WeatherState state : WeatherState.values()) {
			check(lang, "almanac.weather." + state.id(), missing);
		}
		check(lang, "almanac.weather.unknown", missing);
		for (String slot : List.of("morning", "afternoon", "evening", "night")) {
			check(lang, "almanac.slot." + slot, missing);
		}
		for (Wind.Force force : Wind.Force.values()) {
			check(lang, "almanac.wind." + force.id(), missing);
		}
		for (String point : List.of("n", "ne", "e", "se", "s", "sw", "w", "nw")) {
			check(lang, "almanac.direction." + point, missing);
			assertEquals(point, new Wind(List.of("n", "ne", "e", "se", "s", "sw", "w", "nw").indexOf(point) * 45.0, 0.5).compassPoint());
		}
		assertEquals(List.of(), missing, "keys missing from " + LANG);
	}

	private static void check(JsonObject lang, String key, List<String> missing) {
		if (!lang.has(key) && !missing.contains(key)) {
			missing.add(key);
		}
	}
}
