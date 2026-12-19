package io.github.bokoehler.almanac.client;

import io.github.bokoehler.almanac.Almanac;
import net.fabricmc.api.ClientModInitializer;

/** Client entrypoint: colours, sky, particles, HUD and sounds will be set up here. */
public final class AlmanacClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientBiomeClimates.register();
		AlmanacDebugEntries.register();
		SeasonalColors.register();
		Almanac.LOGGER.info("Almanac client initialized");
	}
}
