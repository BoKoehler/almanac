package io.github.bokoehler.almanac.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.terraformersmc.modmenu.ModMenu;
import com.terraformersmc.modmenu.api.ModMenuApi;
import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.calendar.AlmanacCalendar;
import io.github.bokoehler.almanac.calendar.CalendarDate;
import io.github.bokoehler.almanac.calendar.Season;
import io.github.bokoehler.almanac.calendar.YearClock;
import io.github.bokoehler.almanac.client.SeasonalColors;
import io.github.bokoehler.almanac.client.config.AlmanacConfigScreen;
import io.github.bokoehler.almanac.client.config.AlmanacOptionsButton;
import io.github.bokoehler.almanac.climate.ClimateBreakdown;
import io.github.bokoehler.almanac.climate.TintKind;
import io.github.bokoehler.almanac.config.Feature;
import io.github.bokoehler.almanac.config.Preset;
import io.github.bokoehler.almanac.config.Toggle;
import io.github.bokoehler.almanac.world.BiomeClimateTable;
import io.github.bokoehler.almanac.world.BiomeClimates;
import io.github.bokoehler.almanac.world.ClimateSettings;
import io.github.bokoehler.almanac.world.SeasonalPrecipitation;
import io.github.bokoehler.almanac.world.WorldClimate;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.clock.ClockInstance;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;

/**
 * Client-side test: the server's calendar, biome climate table and climate settings reach the client,
 * on join and when they change; the client computes the same climate as the server; Almanac's F3 lines
 * draw; the client draws the rain or snow the server decides; and the client's year clock and year
 * timeline match the server's (brighter stars in winter, warmer autumn sunsets); the client's clock
 * runs at the server's seasonal rate; and grass, leaves and water take their seasonal colours, per
 * tree type, and go back to vanilla's when switched off; and the config screen opens from vanilla's
 * Options screen (and from Mod Menu, which this test runs with), and what is changed there is saved and
 * applied to the running world. Run with
 * {@code ./gradlew runClientGameTest} (needs a display; on a headless machine use {@code xvfb-run}).
 * Screenshots go to {@code build/run/clientGameTest/screenshots}.
 */
public class AlmanacClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();

			CalendarDate onJoin = context.computeOnClient(client -> AlmanacCalendar.today(client.level));
			CalendarDate onServer = world.getServer().computeOnServer(AlmanacCalendar::today);
			check(onJoin.equals(onServer), "client date on join " + onJoin + " should match the server's " + onServer);

			BiomeClimateTable clientTable = context.computeOnClient(client -> BiomeClimates.clientTable());
			check(clientTable != null, "the client should have received the biome climate table while joining");
			boolean sameTable = world.getServer().computeOnServer(server -> BiomeClimates.serverTable().profiles().equals(clientTable.profiles())
					&& BiomeClimates.serverTable().thinWater().equals(clientTable.thinWater()));
			check(sameTable, "the client's biome climate table should match the server's");

			world.getServer().runCommand("almanac date set summer 10");
			context.waitFor(client -> {
				CalendarDate date = AlmanacCalendar.today(client.level);
				return date.season() == Season.SUMMER && date.dayOfSeason() == 10;
			}, 40);

			context.takeScreenshot("almanac-calendar-world");

			// The client works out the same climate as the server where the player stands. Freeze time
			// first so both sides read the same clock.
			world.getServer().runCommand("gamerule advance_time false");
			context.waitTicks(5);
			ClimateSettings clientSettings = context.computeOnClient(client -> WorldClimate.settings(client.level));
			ClimateSettings serverSettings = world.getServer().computeOnServer(WorldClimate::settings);
			check(clientSettings.equals(serverSettings), "client climate settings " + clientSettings + " should match the server's " + serverSettings);
			BlockPos pos = context.computeOnClient(client -> client.player.blockPosition());
			ClimateBreakdown climateOnClient = context.computeOnClient(client -> WorldClimate.breakdown(client.level, pos));
			ClimateBreakdown climateOnServer = world.getServer().computeOnServer(server -> WorldClimate.breakdown(server.overworld(), pos));
			check(Math.abs(climateOnClient.temperature() - climateOnServer.temperature()) < 1e-6,
					"client temperature " + climateOnClient.temperature() + " should match the server's " + climateOnServer.temperature());
			check(climateOnClient.moisture() == climateOnServer.moisture(), "client wetness should match the server's");

			// Almanac's F3 lines, switched on the way a player would in the debug options screen.
			context.runOnClient(client -> {
				client.debugEntries.setStatus(Almanac.id("almanac_calendar"), DebugScreenEntryStatus.ALWAYS_ON);
				client.debugEntries.setStatus(Almanac.id("almanac_climate"), DebugScreenEntryStatus.ALWAYS_ON);
				client.debugEntries.setOverlayVisible(true);
			});
			context.waitTicks(2);
			context.takeScreenshot("almanac-f3");

			// Snow on a winter night, high up: rain or snow follows Almanac's temperature, and the client
			// draws what the server decides.
			world.getServer().runCommand("almanac date set winter 14");
			world.getServer().runCommand("time set 23000");
			world.getServer().runCommand("gamemode spectator @a");
			world.getServer().runCommand("tp @a ~ 300 ~ 0 30");
			world.getServer().runCommand("weather rain 6000");
			context.waitFor(client -> client.level.getRainLevel(1.0F) > 0.95F && client.player.getY() > 290, 300);
			BlockPos high = context.computeOnClient(client -> client.player.blockPosition());
			Biome.Precipitation fallsOnClient = context.computeOnClient(client -> client.level.getPrecipitationAt(high));
			Biome.Precipitation fallsOnServer = world.getServer().computeOnServer(server -> {
				ServerLevel level = server.overworld();
				Biome biome = level.getBiome(high).value();
				return SeasonalPrecipitation.adjust(level, biome, high, biome.getPrecipitationAt(high, level.getSeaLevel()));
			});
			check(fallsOnClient == fallsOnServer, "the client draws " + fallsOnClient + " where the server decides " + fallsOnServer);
			check(fallsOnClient == Biome.Precipitation.SNOW, "a winter night 300 blocks up should give snow, not " + fallsOnClient);
			context.waitTicks(20);
			context.takeScreenshot("almanac-snow");
			context.runOnClient(client -> client.debugEntries.setOverlayVisible(false));

			// The year timeline. The client's year clock reads what the server's does (time is frozen)...
			long yearOnServer = world.getServer().computeOnServer(server -> yearClockTicks(server.overworld()));
			long yearOnClient = context.computeOnClient(client -> yearClockTicks(client.level));
			check(yearOnClient == yearOnServer, "client year clock " + yearOnClient + " should match the server's " + yearOnServer);
			check(context.computeOnClient(client -> WorldClimate.yearTimelineActive(client.level)), "the year timeline should be on for the client");

			// ...winter stars are brighter than summer stars, on both sides alike...
			world.getServer().runCommand("weather clear");
			world.getServer().runCommand("time set 18000");
			world.getServer().runCommand("tp @a ~ ~ ~ 0 -70");
			context.waitFor(client -> client.level.getRainLevel(1.0F) == 0.0F, 300);
			context.waitTicks(5);
			float winterStars = starsOnClient(context);
			float winterStarsOnServer = starsOnServer(world, context);
			check(Math.abs(winterStars - winterStarsOnServer) < 1e-4F,
					"client star brightness " + winterStars + " should match the server's " + winterStarsOnServer);
			context.takeScreenshot("almanac-winter-stars");

			world.getServer().runCommand("almanac date set summer 14");
			context.waitFor(client -> AlmanacCalendar.today(client.level).season() == Season.SUMMER, 40);
			context.waitTicks(5);
			float summerStars = starsOnClient(context);
			check(winterStars > summerStars * 1.5F, "winter stars (" + winterStars + ") should be much brighter than summer stars (" + summerStars + ")");
			context.takeScreenshot("almanac-summer-stars");

			// ...and autumn sunsets are a deeper orange than summer ones.
			world.getServer().runCommand("time set 12400");
			world.getServer().runCommand("tp @a ~ ~ ~ 90 -5");
			context.waitTicks(5);
			context.takeScreenshot("almanac-summer-sunset");
			world.getServer().runCommand("almanac date set autumn 14");
			context.waitFor(client -> AlmanacCalendar.today(client.level).season() == Season.AUTUMN, 40);
			context.waitTicks(5);
			context.takeScreenshot("almanac-autumn-sunset");

			// Seasonal day length: with time running again, a midsummer day runs the clock slower on both sides.
			world.getServer().runCommand("almanac date set summer 9");
			world.getServer().runCommand("time set 6000");
			world.getServer().runCommand("gamerule advance_time true");
			context.waitTicks(5);
			float rateOnServer = world.getServer().computeOnServer(server -> overworldClock(server.overworld()).rate());
			float rateOnClient = context.computeOnClient(client -> overworldClock(client.level).rate());
			check(rateOnServer < 0.8F, "a midsummer day should run the clock slowly, at " + rateOnServer);
			check(rateOnClient == rateOnServer, "client clock rate " + rateOnClient + " should match the server's " + rateOnServer);

			seasonalColours(context, world);
			configScreen(context, world);
			modMenu(context);
		}
	}

	/**
	 * With Mod Menu installed (the client test runs with it), Almanac's entry in its list has a config
	 * button, and it opens Almanac's screen.
	 */
	private static void modMenu(ClientGameTestContext context) {
		check(FabricLoader.getInstance().isModLoaded("modmenu"), "the client test should run with Mod Menu");
		check(context.computeOnClient(client -> ModMenu.hasConfigScreen(Almanac.MOD_ID)), "Mod Menu should offer Almanac's config screen");
		context.setScreen(() -> ModMenuApi.createModsScreen(null));
		context.waitTicks(5);
		context.takeScreenshot("almanac-modmenu");
		context.setScreen(() -> ModMenu.getConfigScreen(Almanac.MOD_ID, null));
		check(context.computeOnClient(client -> client.gui.screen() instanceof AlmanacConfigScreen), "Mod Menu's config button should open Almanac's screen");
		context.setScreen(() -> null);
	}

	/**
	 * The config screen: opened from vanilla's Options screen, edited the way a player would (the preset
	 * and two switches), and saved with Done, which applies to the running world at once: the integrated
	 * server syncs the new climate settings and the colours go back to vanilla's. The file is put back
	 * afterwards.
	 */
	private static void configScreen(ClientGameTestContext context, TestSingleplayerContext world) {
		String savedFile = readConfigFile();
		context.runOnClient(client -> {
			client.debugEntries.setStatus(Almanac.id("almanac_calendar"), DebugScreenEntryStatus.IN_OVERLAY);
			client.debugEntries.setStatus(Almanac.id("almanac_climate"), DebugScreenEntryStatus.IN_OVERLAY);
		});
		context.setScreen(() -> new OptionsScreen(null, Minecraft.getInstance().options));
		context.waitTicks(2);
		// A resize runs Fabric's screen events again; the button must not be added twice.
		context.runOnClient(client -> {
			Screen options = client.gui.screen();
			options.resize(options.width, options.height);
		});
		int buttons = context.computeOnClient(client -> countButtons(client.gui.screen(), Component.translatable(AlmanacOptionsButton.TRANSLATION_KEY).getString()));
		check(buttons == 1, "the Options screen should have one Almanac button after a resize, had " + buttons);
		context.takeScreenshot("almanac-options");

		context.clickScreenButton(AlmanacOptionsButton.TRANSLATION_KEY);
		check(context.computeOnClient(client -> client.gui.screen() instanceof AlmanacConfigScreen), "the Almanac button should open the config screen");
		context.waitTicks(2);
		context.takeScreenshot("almanac-config");

		// Cozy to Scenery is three clicks (Survival, Hardcore, Scenery). Scenery leaves the weather to
		// vanilla, which the weather switch now shows.
		for (int i = 0; i < 3; i++) {
			pressInConfigList(context, "almanac.config.preset");
		}
		check(context.computeOnClient(client -> ((AlmanacConfigScreen) client.gui.screen()).edited().preset()) == Preset.SCENERY, "the preset should now be Scenery");
		String weatherRow = context.computeOnClient(client -> configListWidget(client.gui.screen(), "almanac.config.feature.weather.schedule").getMessage().getString());
		String offFromPreset = Component.translatable("almanac.config.toggle.preset", CommonComponents.OPTION_OFF).getString();
		check(weatherRow.endsWith(offFromPreset), "with Scenery the weather switch should read \"" + offFromPreset + "\", was \"" + weatherRow + "\"");
		// One click on a switch the preset turns on turns it off.
		pressInConfigList(context, "almanac.config.feature.visuals.seasonal_colors");
		pressInConfigList(context, "almanac.config.feature.weather.seasonal_precipitation");
		context.runOnClient(client -> configList(client.gui.screen()).setScrollAmount(configList(client.gui.screen()).maxScrollAmount() * 0.45));
		context.waitTicks(2);
		context.takeScreenshot("almanac-config-edited");
		check(Almanac.config().preset() == Preset.COZY, "nothing changes before Done");

		long redraws = context.computeOnClient(client -> SeasonalColors.redraws());
		context.clickScreenButton("gui.done");
		check(context.computeOnClient(client -> client.gui.screen() instanceof OptionsScreen), "Done should go back to the Options screen");
		context.setScreen(() -> null);

		check(Almanac.config().preset() == Preset.SCENERY, "Done should make Scenery the live preset");
		check(!Almanac.config().isEnabled(Feature.WEATHER_SCHEDULE), "Scenery should turn the weather plan off");
		check(Almanac.config().toggle(Feature.SEASONAL_COLORS) == Toggle.OFF, "seasonal colours should be switched off");
		String written = readConfigFile();
		check(written != null && written.contains("\"preset\": \"SCENERY\"") && written.contains("\"visuals.seasonal_colors\": \"off\""),
				"Done should write the file, which reads: " + written);
		// Applied to the running world: the integrated server synced the new setting, and the colours went back to vanilla's.
		context.waitFor(client -> !WorldClimate.settings(client.level).seasonalPrecipitation(), 100);
		context.waitFor(client -> SeasonalColors.paletteDate() == null && SeasonalColors.redraws() > redraws && !SeasonalColors.redrawing(), 100);
		world.getConnection().waitForChunksRender();
		context.waitTicks(5);
		context.takeScreenshot("almanac-config-applied");

		// Put the file back the way it was.
		restoreConfigFile(savedFile);
		context.runOnClient(client -> Almanac.reloadConfig());
		world.getServer().runOnServer(Almanac::applyConfig);
		context.waitFor(client -> WorldClimate.settings(client.level).seasonalPrecipitation() && SeasonalColors.paletteDate() != null, 100);
	}

	private static OptionsList configList(Screen screen) {
		for (GuiEventListener child : screen.children()) {
			if (child instanceof OptionsList list) {
				return list;
			}
		}
		throw new AssertionError("the config screen has no options list");
	}

	/** The widget in the config screen's list whose text starts with the name {@code key} translates to. */
	private static AbstractWidget configListWidget(Screen screen, String key) {
		String name = Component.translatable(key).getString() + ": ";
		for (Object entry : configList(screen).children()) {
			for (GuiEventListener element : ((ContainerEventHandler) entry).children()) {
				if (element instanceof AbstractWidget widget && widget.getMessage().getString().startsWith(name)) {
					return widget;
				}
			}
		}
		throw new AssertionError("no \"" + name + "...\" in the config screen");
	}

	/** Clicks a button in the config screen's list, as a player would. */
	private static void pressInConfigList(ClientGameTestContext context, String key) {
		context.runOnClient(client -> ((AbstractButton) configListWidget(client.gui.screen(), key)).onPress(new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)));
	}

	private static int countButtons(Screen screen, String text) {
		int count = 0;
		for (GuiEventListener child : screen.children()) {
			if (child instanceof AbstractWidget widget && widget.getMessage().getString().equals(text)) {
				count++;
			}
		}
		return count;
	}

	private static @Nullable String readConfigFile() {
		try {
			return Files.exists(Almanac.configPath()) ? Files.readString(Almanac.configPath()) : null;
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void restoreConfigFile(@Nullable String saved) {
		try {
			if (saved == null) {
				Files.deleteIfExists(Almanac.configPath());
			} else {
				Files.writeString(Almanac.configPath(), saved);
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/**
	 * Seasonal colours: a row of oak, birch, dark oak and spruce trees beside a pond, seen through the
	 * year. Checks the tints the client works out (which also shows the tint caches were cleared) and
	 * takes a screenshot per season (which shows the chunks were redrawn).
	 */
	private static void seasonalColours(ClientGameTestContext context, TestSingleplayerContext world) {
		world.getServer().runCommand("gamerule advance_time false");
		world.getServer().runCommand("time set 6000");
		world.getServer().runCommand("weather clear");
		BlockPos ground = world.getServer().computeOnServer(server -> {
			BlockPos spawn = server.overworld().getRespawnData().pos();
			return server.overworld().getHeightmapPos(Heightmap.Types.WORLD_SURFACE, spawn);
		});
		int x = ground.getX();
		int y = ground.getY();
		int z = ground.getZ();
		world.getServer().runCommand(String.format("fill %d %d %d %d %d %d short_grass replace air", x - 12, y, z - 2, x + 12, y, z + 1));
		world.getServer().runCommand(String.format("fill %d %d %d %d %d %d water", x - 6, y - 1, z - 7, x + 6, y - 1, z - 4));
		world.getServer().runCommand(String.format("place feature minecraft:oak %d %d %d", x - 9, y, z + 3));
		world.getServer().runCommand(String.format("place feature minecraft:birch %d %d %d", x - 3, y, z + 5));
		world.getServer().runCommand(String.format("place feature minecraft:dark_oak %d %d %d", x + 3, y, z + 3));
		world.getServer().runCommand(String.format("place feature minecraft:spruce %d %d %d", x + 9, y, z + 5));
		world.getServer().runCommand(String.format("tp @a %d %d %d 0 12", x, y + 4, z - 16));
		context.waitFor(client -> client.level.getRainLevel(1.0F) == 0.0F && client.player.getY() < y + 10, 300);

		BlockPos oak = findOnClient(context, Blocks.OAK_LEAVES, x - 9, y, z + 3);
		BlockPos birch = findOnClient(context, Blocks.BIRCH_LEAVES, x - 3, y, z + 5);
		BlockPos darkOak = findOnClient(context, Blocks.DARK_OAK_LEAVES, x + 3, y, z + 3);
		BlockPos spruce = findOnClient(context, Blocks.SPRUCE_LEAVES, x + 9, y, z + 5);
		BlockPos water = new BlockPos(x, y - 1, z - 5);

		showColours(context, world, "spring 20", "almanac-colors-spring");

		showColours(context, world, "summer 14", "almanac-colors-summer");
		int summerOak = tint(context, oak, TintKind.OAK);
		int vanillaOak = context.computeOnClient(client -> BiomeColors.getAverageFoliageColor(client.level, oak));
		// Close to vanilla's green, but not equal: the year's personality (a drought, a cool summer) shows.
		check(green(summerOak) > red(summerOak) + 25 && difference(summerOak, vanillaOak) <= 30,
				String.format("summer oak %06X should be green, near vanilla's %06X", summerOak & 0xFFFFFF, vanillaOak & 0xFFFFFF));

		showColours(context, world, "autumn 21", "almanac-colors-autumn");
		int autumnOak = tint(context, oak, TintKind.OAK);
		int autumnBirch = tint(context, birch, TintKind.BIRCH);
		int autumnDarkOak = tint(context, darkOak, TintKind.DARK_OAK);
		int autumnSpruce = tint(context, spruce, TintKind.SPRUCE);
		check(red(autumnOak) > green(autumnOak) + 30, String.format("autumn oak should be russet: %06X", autumnOak & 0xFFFFFF));
		check(difference(autumnOak, vanillaOak) > difference(summerOak, vanillaOak) + 40, "autumn changes oak far more than summer");
		check(red(autumnBirch) > blue(autumnBirch) + 80 && green(autumnBirch) > blue(autumnBirch) + 60,
				String.format("autumn birch should be gold: %06X", autumnBirch & 0xFFFFFF));
		check(red(autumnDarkOak) > green(autumnDarkOak) * 3 / 2, String.format("autumn dark oak should be deep red: %06X", autumnDarkOak & 0xFFFFFF));
		check(green(autumnSpruce) >= red(autumnSpruce), String.format("spruce should stay green: %06X", autumnSpruce & 0xFFFFFF));
		check(context.computeOnClient(client -> client.level.getBlockState(oak).is(Blocks.OAK_LEAVES)), "the oak's leaves are still there");

		// Switched off, the colours go back to vanilla's.
		long redraws = context.computeOnClient(client -> SeasonalColors.redraws());
		context.runOnClient(client -> Almanac.config().setToggle(Feature.SEASONAL_COLORS, Toggle.OFF));
		context.waitFor(client -> SeasonalColors.redraws() > redraws && !SeasonalColors.redrawing(), 100);
		world.getConnection().waitForChunksRender();
		context.waitTicks(5);
		int offOak = tint(context, oak, TintKind.OAK);
		check(offOak == vanillaOak, String.format("with seasonal colours off, oak %06X should be vanilla's %06X", offOak & 0xFFFFFF, vanillaOak & 0xFFFFFF));
		context.takeScreenshot("almanac-colors-off");
		context.runOnClient(client -> Almanac.config().setToggle(Feature.SEASONAL_COLORS, Toggle.PRESET));

		showColours(context, world, "winter 14", "almanac-colors-winter");
		int winterOak = tint(context, oak, TintKind.OAK);
		check(red(winterOak) >= green(winterOak) - 10 && blue(winterOak) < green(winterOak),
				String.format("winter oak should be brown: %06X", winterOak & 0xFFFFFF));
		int winterWater = tint(context, water, TintKind.WATER);
		int vanillaWater = context.computeOnClient(client -> BiomeColors.getAverageWaterColor(client.level, water));
		check(blue(winterWater) < blue(vanillaWater) - 10,
				String.format("winter water %06X should be darker than vanilla's %06X", winterWater & 0xFFFFFF, vanillaWater & 0xFFFFFF));
	}

	/** Sets the date and waits until the client has redrawn the world with that day's colours. */
	private static void showColours(ClientGameTestContext context, TestSingleplayerContext world, String date, String screenshot) {
		long redraws = context.computeOnClient(client -> SeasonalColors.redraws());
		world.getServer().runCommand("almanac date set " + date);
		CalendarDate expected = world.getServer().computeOnServer(AlmanacCalendar::today);
		context.waitFor(client -> expected.equals(SeasonalColors.paletteDate()) && SeasonalColors.redraws() > redraws
				&& !SeasonalColors.redrawing(), 100);
		world.getConnection().waitForChunksRender();
		context.waitTicks(5);
		context.takeScreenshot(screenshot);
	}

	private static int tint(ClientGameTestContext context, BlockPos pos, TintKind kind) {
		return context.computeOnClient(client -> client.level.getBlockTint(pos, SeasonalColors.resolver(kind)));
	}

	/** A leaf block of the tree planted at (x, y, z), once the client has received it. */
	private static BlockPos findOnClient(ClientGameTestContext context, Block block, int x, int y, int z) {
		context.waitFor(client -> findLeaf(client.level, block, x, y, z) != null, 100);
		return context.computeOnClient(client -> findLeaf(client.level, block, x, y, z));
	}

	private static @Nullable BlockPos findLeaf(Level level, Block block, int x, int y, int z) {
		for (BlockPos pos : BlockPos.betweenClosed(x - 3, y + 2, z - 3, x + 3, y + 9, z + 3)) {
			if (level.getBlockState(pos).is(block)) {
				return pos.immutable();
			}
		}
		return null;
	}

	private static int red(int color) {
		return (color >> 16) & 0xFF;
	}

	private static int green(int color) {
		return (color >> 8) & 0xFF;
	}

	private static int blue(int color) {
		return color & 0xFF;
	}

	private static int difference(int a, int b) {
		return Math.max(Math.abs(red(a) - red(b)), Math.max(Math.abs(green(a) - green(b)), Math.abs(blue(a) - blue(b))));
	}

	private static ClockInstance overworldClock(Level level) {
		return level.clockManager().getInstance(level.registryAccess().getOrThrow(WorldClocks.OVERWORLD));
	}

	private static long yearClockTicks(Level level) {
		return level.clockManager()
				.getInstance(level.registryAccess().lookupOrThrow(Registries.WORLD_CLOCK).getOrThrow(YearClock.KEY))
				.totalTicks();
	}

	private static float starsOnClient(ClientGameTestContext context) {
		return context.computeOnClient(client -> client.level.environmentAttributes()
				.getValue(EnvironmentAttributes.STAR_BRIGHTNESS, client.player.position()));
	}

	private static float starsOnServer(TestSingleplayerContext world, ClientGameTestContext context) {
		Vec3 pos = context.computeOnClient(client -> client.player.position());
		return world.getServer().computeOnServer(server -> server.overworld().environmentAttributes()
				.getValue(EnvironmentAttributes.STAR_BRIGHTNESS, pos));
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
