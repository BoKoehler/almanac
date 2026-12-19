package io.github.bokoehler.almanac.gametest;

import io.github.bokoehler.almanac.calendar.AlmanacCalendar;
import io.github.bokoehler.almanac.calendar.CalendarDate;
import io.github.bokoehler.almanac.calendar.Season;
import io.github.bokoehler.almanac.world.BiomeClimateTable;
import io.github.bokoehler.almanac.world.BiomeClimates;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Client-side test: the server's calendar and biome climate table reach the client, on join and when
 * they change. Run with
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
			boolean sameTable = world.getServer().computeOnServer(server -> BiomeClimates.serverTable().profiles().equals(clientTable.profiles()));
			check(sameTable, "the client's biome climate table should match the server's");

			world.getServer().runCommand("almanac date set summer 10");
			context.waitFor(client -> {
				CalendarDate date = AlmanacCalendar.today(client.level);
				return date.season() == Season.SUMMER && date.dayOfSeason() == 10;
			}, 40);

			context.takeScreenshot("almanac-calendar-world");
		}
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
