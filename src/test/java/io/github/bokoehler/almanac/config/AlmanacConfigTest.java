package io.github.bokoehler.almanac.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlmanacConfigTest {
	@TempDir
	Path dir;

	@Test
	void defaultsUseCozyPresetAndTickLoggerIsOff() {
		AlmanacConfig config = new AlmanacConfig();
		assertEquals(Preset.COZY, config.preset());
		assertFalse(config.isEnabled(Feature.TICK_LOGGER));
	}

	@Test
	void perFeatureSwitchOverridesPreset() {
		AlmanacConfig config = new AlmanacConfig();
		config.setToggle(Feature.TICK_LOGGER, Toggle.ON);
		assertTrue(config.isEnabled(Feature.TICK_LOGGER));
		config.setToggle(Feature.TICK_LOGGER, Toggle.OFF);
		assertFalse(config.isEnabled(Feature.TICK_LOGGER));
		config.setToggle(Feature.TICK_LOGGER, Toggle.PRESET);
		assertFalse(config.isEnabled(Feature.TICK_LOGGER));
	}

	@Test
	void missingFileIsCreatedWithEveryFeatureListed() throws IOException {
		Path path = dir.resolve("almanac.json");
		ConfigIO.Result result = ConfigIO.loadOrCreate(path);

		assertTrue(result.messages().isEmpty(), () -> result.messages().toString());
		assertTrue(Files.exists(path));
		String json = Files.readString(path);
		assertTrue(json.contains("\"preset\": \"COZY\""), json);
		assertTrue(json.contains("\"debug.tick_logger\": \"preset\""), json);
	}

	@Test
	void savedSwitchesSurviveARoundTrip() throws IOException {
		Path path = dir.resolve("almanac.json");
		AlmanacConfig config = new AlmanacConfig();
		config.setPreset(Preset.HARDCORE);
		config.setToggle(Feature.TICK_LOGGER, Toggle.ON);
		ConfigIO.write(path, config);

		ConfigIO.Result result = ConfigIO.loadOrCreate(path);
		assertTrue(result.messages().isEmpty(), () -> result.messages().toString());
		assertEquals(Preset.HARDCORE, result.config().preset());
		assertTrue(result.config().isEnabled(Feature.TICK_LOGGER));
	}

	@Test
	void brokenJsonFallsBackToDefaultsAndLeavesTheFileAlone() throws IOException {
		Path path = dir.resolve("almanac.json");
		String broken = "{ \"preset\": \"HARDCORE\", ";
		Files.writeString(path, broken);

		ConfigIO.Result result = ConfigIO.loadOrCreate(path);
		assertEquals(Preset.COZY, result.config().preset());
		assertEquals(1, result.messages().size());
		assertEquals(broken, Files.readString(path));
	}

	@Test
	void invalidValuesAreRepairedWithAMessage() throws IOException {
		Path path = dir.resolve("almanac.json");
		Files.writeString(path, """
				{
				  "preset": "BRUTAL",
				  "features": { "debug.tick_logger": "maybe", "made.up": "on" },
				  "debug": { "tickLogIntervalSeconds": 1, "tickSpikeMillis": 50 }
				}
				""");

		ConfigIO.Result result = ConfigIO.loadOrCreate(path);
		AlmanacConfig config = result.config();
		assertEquals(Preset.COZY, config.preset());
		assertEquals(Toggle.PRESET, config.toggle(Feature.TICK_LOGGER));
		assertEquals(5, config.debug().tickLogIntervalSeconds());
		assertEquals(4, result.messages().size(), () -> result.messages().toString());
	}

	@Test
	void seasonsAdvanceInEveryPresetAndSeasonLengthIsClamped() throws IOException {
		for (Preset preset : Preset.values()) {
			AlmanacConfig config = new AlmanacConfig();
			config.setPreset(preset);
			assertTrue(config.isEnabled(Feature.ADVANCE_SEASONS), preset::name);
		}

		Path path = dir.resolve("almanac.json");
		Files.writeString(path, "{ \"calendar\": { \"daysPerSeason\": 1 } }");
		ConfigIO.Result result = ConfigIO.loadOrCreate(path);
		assertEquals(3, result.config().calendar().daysPerSeason());
		assertEquals(1, result.messages().size(), () -> result.messages().toString());
	}

	@Test
	void seasonalColoursAreOnInEveryPresetAndTheirStrengthIsClamped() throws IOException {
		for (Preset preset : Preset.values()) {
			AlmanacConfig config = new AlmanacConfig();
			config.setPreset(preset);
			assertTrue(config.isEnabled(Feature.SEASONAL_COLORS), preset::name);
		}
		assertEquals(1.0, AlmanacConfig.defaults().visuals().colorStrength());

		Path path = dir.resolve("almanac.json");
		Files.writeString(path, "{ \"visuals\": { \"colorStrength\": 7 } }");
		ConfigIO.Result result = ConfigIO.loadOrCreate(path);
		assertEquals(1.5, result.config().visuals().colorStrength());
		assertEquals(1, result.messages().size(), () -> result.messages().toString());
		assertTrue(Files.readString(path).contains("\"colorStrength\": 1.5"));
	}

	@Test
	void featuresMissingFromAnOlderFileAreAddedToIt() throws IOException {
		Path path = dir.resolve("almanac.json");
		Files.writeString(path, "{ \"preset\": \"SCENERY\" }");

		ConfigIO.Result result = ConfigIO.loadOrCreate(path);
		assertEquals(Preset.SCENERY, result.config().preset());
		assertTrue(Files.readString(path).contains("\"debug.tick_logger\""));
	}
}
