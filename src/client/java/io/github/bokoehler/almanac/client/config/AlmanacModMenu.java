package io.github.bokoehler.almanac.client.config;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Optional Mod Menu integration: Almanac's entry in Mod Menu's list gets a config button that opens
 * {@link AlmanacConfigScreen}. Mod Menu is a compile-only dependency; this class is named only in the
 * {@code modmenu} entrypoint, which nothing reads unless Mod Menu is installed, so without Mod Menu it is
 * never loaded. The Options screen button works either way.
 */
public final class AlmanacModMenu implements ModMenuApi {
	@Override
	public ConfigScreenFactory<AlmanacConfigScreen> getModConfigScreenFactory() {
		return AlmanacConfigScreen::new;
	}
}
