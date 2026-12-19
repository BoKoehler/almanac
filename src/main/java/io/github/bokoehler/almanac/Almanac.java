package io.github.bokoehler.almanac;

import io.github.bokoehler.almanac.calendar.AlmanacCalendar;
import io.github.bokoehler.almanac.calendar.ClockRate;
import io.github.bokoehler.almanac.calendar.YearClock;
import io.github.bokoehler.almanac.config.AlmanacConfig;
import io.github.bokoehler.almanac.config.ConfigIO;
import io.github.bokoehler.almanac.content.AlmanacCommands;
import io.github.bokoehler.almanac.debug.FastForward;
import io.github.bokoehler.almanac.debug.TickTimeLogger;
import io.github.bokoehler.almanac.world.BiomeClimates;
import io.github.bokoehler.almanac.world.WeatherAuthority;
import io.github.bokoehler.almanac.world.WorldClimate;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

/** Common entrypoint: runs on both the client and the dedicated server. */
public final class Almanac implements ModInitializer {
	public static final String MOD_ID = "almanac";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static volatile AlmanacConfig config = AlmanacConfig.defaults();

	@Override
	public void onInitialize() {
		reloadConfig();
		AlmanacCalendar.register();
		BiomeClimates.register();
		WorldClimate.register();
		WeatherAuthority.register();
		AlmanacCommands.register();
		TickTimeLogger.register();
		FastForward.register();
		ClockRate.register();
		YearClock.register();

		String version = FabricLoader.getInstance().getModContainer(MOD_ID)
				.map(mod -> mod.getMetadata().getVersion().getFriendlyString())
				.orElse("unknown");
		LOGGER.info("Almanac {} initialized (preset: {})", version, config.preset());
	}

	/** The current config. Replaced as a whole on reload, so callers never see a half-loaded config. */
	public static AlmanacConfig config() {
		return config;
	}

	public static void reloadConfig() {
		Path path = FabricLoader.getInstance().getConfigDir().resolve(ConfigIO.FILE_NAME);
		ConfigIO.Result result = ConfigIO.loadOrCreate(path);
		result.messages().forEach(message -> LOGGER.warn("Config: {}", message));
		config = result.config();
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
