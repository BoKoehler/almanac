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
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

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

	/** Where the config file lives: {@code config/almanac.json} in the game or server folder. */
	public static Path configPath() {
		return FabricLoader.getInstance().getConfigDir().resolve(ConfigIO.FILE_NAME);
	}

	/**
	 * Reads the config file again and makes it the live config. Problems are logged and also returned, so
	 * a command can show them. A running server still needs {@link #applyConfig(MinecraftServer)}.
	 */
	public static List<String> reloadConfig() {
		ConfigIO.Result result = ConfigIO.loadOrCreate(configPath());
		result.messages().forEach(message -> LOGGER.warn("Config: {}", message));
		config = result.config();
		return result.messages();
	}

	/**
	 * Makes a copy of {@code edited} the live config and writes it to the file. The live config changes
	 * even if the file can't be written (the exception says why). A running server still needs
	 * {@link #applyConfig(MinecraftServer)}.
	 */
	public static void saveConfig(AlmanacConfig edited) throws IOException {
		AlmanacConfig copy = ConfigIO.copy(edited);
		config = copy;
		ConfigIO.write(configPath(), copy);
	}

	/**
	 * Brings a running server in line with the live config, at once: the season length, and the settings
	 * clients follow (rain or snow by climate, the year timeline). Everything else reads the config every
	 * tick. Call on the server thread.
	 */
	public static void applyConfig(MinecraftServer server) {
		AlmanacCalendar.applySeasonLength(server);
		WorldClimate.refreshSettings(server);
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
