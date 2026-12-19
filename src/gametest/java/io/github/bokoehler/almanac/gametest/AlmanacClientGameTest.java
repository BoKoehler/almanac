package io.github.bokoehler.almanac.gametest;

import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.calendar.AlmanacCalendar;
import io.github.bokoehler.almanac.calendar.CalendarDate;
import io.github.bokoehler.almanac.calendar.Season;
import io.github.bokoehler.almanac.climate.ClimateBreakdown;
import io.github.bokoehler.almanac.world.BiomeClimateTable;
import io.github.bokoehler.almanac.world.BiomeClimates;
import io.github.bokoehler.almanac.world.ClimateSettings;
import io.github.bokoehler.almanac.world.SeasonalPrecipitation;
import io.github.bokoehler.almanac.world.WorldClimate;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;

/**
 * Client-side test: the server's calendar, biome climate table and climate settings reach the client,
 * on join and when they change; the client computes the same climate as the server; Almanac's F3 lines
 * draw; and the client draws the rain or snow the server decides. Run with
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
		}
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
