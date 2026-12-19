package io.github.bokoehler.almanac.gametest;

import io.github.bokoehler.almanac.world.BiomeClimateTable;
import io.github.bokoehler.almanac.world.BiomeClimates;
import io.github.bokoehler.almanac.world.SeasonalPrecipitation;
import io.github.bokoehler.almanac.world.WorldClimate;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Set;

/**
 * Rain or snow by Almanac's temperature. None of these change the clock, the date or the weather, so
 * they run alongside the ordered sequence in {@link CalendarGameTests} and check rules that hold
 * whatever the date is.
 */
public class WeatherGameTests {
	@GameTest
	public void seasonalPrecipitationIsOnAndSynced(GameTestHelper helper) {
		helper.assertTrue(WorldClimate.settings(helper.getLevel().getServer()).seasonalPrecipitation(),
				"the default preset turns seasonal rain and snow on, and the synced settings say so");
		helper.succeed();
	}

	@GameTest
	public void riversBeachesAndShoresAreThinWater(GameTestHelper helper) {
		BiomeClimateTable table = BiomeClimates.serverTable();
		for (ResourceKey<Biome> biome : Set.of(Biomes.RIVER, Biomes.FROZEN_RIVER, Biomes.BEACH, Biomes.SNOWY_BEACH, Biomes.STONY_SHORE)) {
			helper.assertTrue(table.thinWater().contains(biome), biome.identifier() + " should follow the land beside it");
		}
		for (ResourceKey<Biome> biome : Set.of(Biomes.PLAINS, Biomes.OCEAN, Biomes.SNOWY_PLAINS, Biomes.SWAMP)) {
			helper.assertFalse(table.thinWater().contains(biome), biome.identifier() + " is not thin water");
		}
		helper.succeed();
	}

	@GameTest
	public void nothingFallsWhereVanillaNeverRains(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		Biome desert = biome(level.getServer(), Biomes.DESERT).value();
		BlockPos high = helper.absolutePos(BlockPos.ZERO).atY(2000);
		helper.assertValueEqual(SeasonalPrecipitation.adjust(level, desert, high, desert.getPrecipitationAt(high, level.getSeaLevel())),
				Biome.Precipitation.NONE, "a desert never gets rain or snow, even high up");
		Biome plains = biome(level.getServer(), Biomes.PLAINS).value();
		helper.assertValueEqual(SeasonalPrecipitation.adjust(level, plains, high, Biome.Precipitation.RAIN),
				Biome.Precipitation.SNOW, "plains 2000 blocks up are far below freezing");
		helper.succeed();
	}

	/** A river beside snowy plains takes their temperature whenever its own would give rain. */
	@GameTest(maxTicks = 40)
	public void riversTakeTheTemperatureOfColderLandBeside(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		BlockPos origin = helper.absolutePos(BlockPos.ZERO);
		int minX = origin.getX() >> 4 << 4;
		int minZ = origin.getZ() >> 4 << 4;
		// The neighbour search samples biomes at the surface of four columns in each chunk.
		int low = Integer.MAX_VALUE;
		int top = Integer.MIN_VALUE;
		for (int dz = 4; dz < 16; dz += 8) {
			for (int dx = 4; dx < 16; dx += 8) {
				int height = level.getHeight(Heightmap.Types.MOTION_BLOCKING, minX + dx, minZ + dz);
				low = Math.min(low, height);
				top = Math.max(top, height);
			}
		}
		int fromY = Math.max(level.getMinY(), low - 8);
		int toY = Math.min(level.getMaxY(), top + 8);
		run(server, "fillbiome %d %d %d %d %d %d minecraft:snowy_plains", minX, fromY, minZ, minX + 15, toY, minZ + 15);
		run(server, "fillbiome %d %d %d %d %d %d minecraft:river", minX, fromY, minZ, minX + 3, toY, minZ + 3);

		helper.runAfterDelay(2, () -> {
			Holder<Biome> river = biome(server, Biomes.RIVER);
			Holder<Biome> snowy = biome(server, Biomes.SNOWY_PLAINS);
			int tookLand = 0;
			for (int y = 80; y <= 1200; y += 40) {
				BlockPos pos = new BlockPos(minX + 1, y, minZ + 1);
				double own = WorldClimate.breakdown(level, river, y).temperature();
				double land = WorldClimate.breakdown(level, snowy, y).temperature();
				double expected = own < SeasonalPrecipitation.SNOW_BELOW ? own : Math.min(own, land);
				double actual = SeasonalPrecipitation.temperature(level, river, pos);
				helper.assertTrue(Math.abs(actual - expected) < 1e-9,
						"river temperature at y=" + y + ": expected " + expected + " (own " + own + ", land " + land + "), was " + actual);
				if (own >= SeasonalPrecipitation.SNOW_BELOW && land < SeasonalPrecipitation.SNOW_BELOW) {
					helper.assertValueEqual(SeasonalPrecipitation.adjust(level, river.value(), pos, Biome.Precipitation.RAIN),
							Biome.Precipitation.SNOW, "snow on the river where the land beside it gets snow, y=" + y);
					tookLand++;
				}
			}
			helper.assertTrue(tookLand > 0, "at some height the river is above freezing while the snowy plains are below");
			helper.succeed();
		});
	}

	private static Holder<Biome> biome(MinecraftServer server, ResourceKey<Biome> key) {
		return server.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key);
	}

	private static void run(MinecraftServer server, String command, Object... args) {
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), String.format(command, args));
	}
}
