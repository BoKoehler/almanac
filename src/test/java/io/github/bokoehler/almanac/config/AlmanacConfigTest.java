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

	@Test
	void presetsAreFilledInFromSceneryToHardcore() {
		// Scenery is visuals only: seasons pass and the world looks seasonal, but the weather stays vanilla's.
		AlmanacConfig scenery = new AlmanacConfig();
		scenery.setPreset(Preset.SCENERY);
		assertTrue(scenery.isEnabled(Feature.ADVANCE_SEASONS));
		assertTrue(scenery.isEnabled(Feature.DAY_LENGTH));
		assertTrue(scenery.isEnabled(Feature.YEAR_TIMELINE));
		assertTrue(scenery.isEnabled(Feature.SEASONAL_COLORS));
		assertTrue(scenery.isEnabled(Feature.SEASONAL_PRECIPITATION));
		assertFalse(scenery.isEnabled(Feature.WEATHER_SCHEDULE));

		// Every other preset includes everything in the one before it.
		Preset[] presets = Preset.values();
		for (int i = 1; i < presets.length; i++) {
			for (Feature feature : Feature.values()) {
				if (feature.enabledByDefaultIn(presets[i - 1])) {
					assertTrue(feature.enabledByDefaultIn(presets[i]), feature + " is in " + presets[i - 1] + " but not " + presets[i]);
				}
			}
		}
		for (Preset preset : new Preset[] {Preset.COZY, Preset.SURVIVAL, Preset.HARDCORE}) {
			assertTrue(Feature.WEATHER_SCHEDULE.enabledByDefaultIn(preset), preset.toString());
		}
		for (Preset preset : presets) {
			assertFalse(Feature.TICK_LOGGER.enabledByDefaultIn(preset), "the tick logger is a debugging aid");
		}
	}

	@Test
	void onlySeasonalColoursAreDecidedByEachPlayer() {
		for (Feature feature : Feature.values()) {
			assertEquals(feature == Feature.SEASONAL_COLORS ? Feature.Scope.PLAYER : Feature.Scope.WORLD, feature.scope(), feature.toString());
		}
	}

	@Test
	void clickingASwitchFirstChangesWhatHappensThenComesBackToThePreset() {
		// Preset gives on: off, on, then back to the preset.
		assertEquals(Toggle.OFF, Toggle.PRESET.next(true));
		assertEquals(Toggle.ON, Toggle.OFF.next(true));
		assertEquals(Toggle.PRESET, Toggle.ON.next(true));
		// Preset gives off: on, off, then back to the preset.
		assertEquals(Toggle.ON, Toggle.PRESET.next(false));
		assertEquals(Toggle.OFF, Toggle.ON.next(false));
		assertEquals(Toggle.PRESET, Toggle.OFF.next(false));
	}

	@Test
	void aCopyCanBeEditedWithoutChangingTheOriginal() {
		AlmanacConfig original = AlmanacConfig.defaults();
		AlmanacConfig copy = ConfigIO.copy(original);
		assertTrue(ConfigIO.same(original, copy));

		copy.setPreset(Preset.SCENERY);
		copy.setToggle(Feature.SEASONAL_COLORS, Toggle.OFF);
		copy.calendar().setDaysPerSeason(12);
		copy.weather().setRainFrequency(2.0);
		copy.visuals().setColorStrength(0.5);
		copy.debug().setTickSpikeMillis(100);

		assertFalse(ConfigIO.same(original, copy));
		assertEquals(Preset.COZY, original.preset());
		assertTrue(original.isEnabled(Feature.SEASONAL_COLORS));
		assertEquals(28, original.calendar().daysPerSeason());
		assertEquals(1.0, original.weather().rainFrequency());
		assertFalse(copy.isEnabled(Feature.WEATHER_SCHEDULE), "Scenery leaves the weather to vanilla");
		assertFalse(copy.isEnabled(Feature.SEASONAL_COLORS));
	}

	@Test
	void settersKeepNumbersInRange() {
		AlmanacConfig config = AlmanacConfig.defaults();
		config.calendar().setDaysPerSeason(1);
		assertEquals(3, config.calendar().daysPerSeason());
		config.calendar().setDaysPerSeason(500);
		assertEquals(120, config.calendar().daysPerSeason());
		config.calendar().setDayLengthStrength(9.0);
		assertEquals(1.5, config.calendar().dayLengthStrength());
		config.weather().setRainFrequency(-1.0);
		assertEquals(0.0, config.weather().rainFrequency());
		config.weather().setRainFrequency(Double.NaN);
		assertEquals(1.0, config.weather().rainFrequency());
		config.visuals().setColorStrength(4.0);
		assertEquals(1.5, config.visuals().colorStrength());
		config.debug().setTickLogIntervalSeconds(1);
		assertEquals(5, config.debug().tickLogIntervalSeconds());
		config.debug().setTickSpikeMillis(1_000_000);
		assertEquals(10_000, config.debug().tickSpikeMillis());
		assertTrue(config.validate().messages().isEmpty(), "values set through the setters are always valid");
	}

	@Test
	void resetPutsEverythingBackButKeepsThePreset() {
		AlmanacConfig config = AlmanacConfig.defaults();
		config.setPreset(Preset.HARDCORE);
		config.setToggle(Feature.TICK_LOGGER, Toggle.ON);
		config.setToggle(Feature.DAY_LENGTH, Toggle.OFF);
		config.calendar().setDaysPerSeason(10);
		config.visuals().setColorStrength(0.2);

		config.resetKeepingPreset();

		assertEquals(Preset.HARDCORE, config.preset());
		for (Feature feature : Feature.values()) {
			assertEquals(Toggle.PRESET, config.toggle(feature), feature.toString());
			assertEquals(feature.enabledByDefaultIn(Preset.HARDCORE), config.isEnabled(feature), feature.toString());
		}
		AlmanacConfig defaults = AlmanacConfig.defaults();
		defaults.setPreset(Preset.HARDCORE);
		assertTrue(ConfigIO.same(defaults, config));
	}
}
