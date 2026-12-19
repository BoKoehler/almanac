package io.github.bokoehler.almanac.world;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.github.bokoehler.almanac.climate.ClimateZone;
import io.github.bokoehler.almanac.climate.ProfileOverride;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfileOverrideCodecTest {
	private static final Path VANILLA_PROFILES = Path.of("src/main/resources/data/minecraft/almanac/biome_profiles");

	private static DataResult<ProfileOverride> parse(String json) {
		return ProfileOverrideCodec.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
	}

	private static String error(String json) {
		DataResult<ProfileOverride> result = parse(json);
		assertTrue(result.isError(), json + " should not parse");
		return result.error().orElseThrow().message();
	}

	@Test
	void readsEveryField() {
		ProfileOverride profile = parse("""
				{"zone": "boreal", "mean_temperature": -2.5, "seasonal_amplitude": 15, "diurnal_range": 8,
				 "seasonal_lag": 0.07, "latitude": 60, "moisture": 0.6}""").getOrThrow();
		assertEquals(ClimateZone.BOREAL, profile.zone().orElseThrow());
		assertEquals(-2.5, profile.meanTemperature().orElseThrow());
		assertEquals(15.0, profile.seasonalAmplitude().orElseThrow());
		assertEquals(8.0, profile.diurnalRange().orElseThrow());
		assertEquals(0.07, profile.seasonalLag().orElseThrow());
		assertEquals(60.0, profile.latitude().orElseThrow());
		assertEquals(0.6, profile.moisture().orElseThrow());
	}

	@Test
	void everyFieldIsOptional() {
		assertEquals(ProfileOverride.EMPTY, parse("{}").getOrThrow());
	}

	@Test
	void badValuesFailWithAClearMessage() {
		String zone = error("{\"zone\": \"tundra\"}");
		assertTrue(zone.contains("Unknown climate zone 'tundra'") && zone.contains("temperate"), zone);
		assertTrue(error("{\"mean_temperature\": 99}").contains("99"));
		error("{\"moisture\": -1}");
		error("{\"mean_temperature\": \"warm\"}");
	}

	@Test
	void writingAndReadingGivesTheSameProfile() {
		ProfileOverride profile = parse("{\"zone\": \"monsoon\", \"moisture\": 0.9}").getOrThrow();
		JsonElement written = ProfileOverrideCodec.CODEC.encodeStart(JsonOps.INSTANCE, profile).getOrThrow();
		assertEquals(profile, ProfileOverrideCodec.CODEC.parse(JsonOps.INSTANCE, written).getOrThrow());
	}

	@Test
	void everyBundledVanillaProfileParsesAndNamesItsZone() throws IOException {
		List<Path> files;
		try (Stream<Path> list = Files.list(VANILLA_PROFILES)) {
			files = list.filter(file -> file.toString().endsWith(".json")).sorted().toList();
		}
		assertEquals(56, files.size(), "one profile per vanilla overworld biome");
		for (Path file : files) {
			ProfileOverride profile = ProfileOverrideCodec.CODEC
					.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file)))
					.getOrThrow(message -> new AssertionError(file + ": " + message));
			assertTrue(profile.zone().isPresent() && profile.meanTemperature().isPresent() && profile.moisture().isPresent(),
					file + " should set zone, mean_temperature and moisture");
		}
	}
}
