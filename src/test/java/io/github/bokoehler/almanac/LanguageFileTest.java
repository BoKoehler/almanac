package io.github.bokoehler.almanac;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.bokoehler.almanac.calendar.Season;
import io.github.bokoehler.almanac.calendar.SubSeason;
import io.github.bokoehler.almanac.climate.ClimateZone;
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
	private static final Pattern REPORT_LINE = Pattern.compile("\\bline\\(\"([a-z0-9_.]+)\"");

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
				if (file.endsWith("ClimateReport.java")) {
					Matcher line = REPORT_LINE.matcher(source);
					while (line.find()) {
						check(lang, "commands.almanac.here." + line.group(1), missing);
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
		assertEquals(List.of(), missing, "keys missing from " + LANG);
	}

	private static void check(JsonObject lang, String key, List<String> missing) {
		if (!lang.has(key) && !missing.contains(key)) {
			missing.add(key);
		}
	}
}
