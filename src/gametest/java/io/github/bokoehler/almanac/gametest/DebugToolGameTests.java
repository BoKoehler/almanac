package io.github.bokoehler.almanac.gametest;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.bokoehler.almanac.climate.ClimateBreakdown;
import io.github.bokoehler.almanac.climate.ClimateSeed;
import io.github.bokoehler.almanac.debug.ClimateReport;
import io.github.bokoehler.almanac.world.BiomeClimates;
import io.github.bokoehler.almanac.world.ClimateSettings;
import io.github.bokoehler.almanac.world.WorldClimate;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Server-side tests for {@code /almanac here} and the live climate it reports. Read-only, so they run in parallel. */
public class DebugToolGameTests {
	@GameTest
	public void climateSettingsComeFromTheWorldSeed(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ClimateSettings settings = WorldClimate.settings(level.getServer());
		helper.assertValueEqual(settings.climateSeed(), ClimateSeed.fromWorldSeed(level.getSeed()), "climate seed");
		helper.assertValueEqual(settings.variationStrength(), WorldClimate.DEFAULT_VARIATION_STRENGTH, "variation strength");
		helper.assertTrue(settings.climateSeed() != level.getSeed(), "the climate seed must not be the world seed");
		helper.succeed();
	}

	@GameTest
	public void theLiveClimateUsesThisSpotsBiome(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(BlockPos.ZERO);
		ClimateBreakdown climate = WorldClimate.breakdown(level, pos);
		helper.assertValueEqual(climate.profile(), BiomeClimates.profile(level, level.getBiome(pos)), "profile behind the live climate");
		helper.assertTrue(Double.isFinite(climate.temperature()), "temperature should be a number, was " + climate.temperature());
		helper.assertValueEqual(climate.temperature(), climate.sample().temperature(), "breakdown vs sample");
		helper.succeed();
	}

	@GameTest
	public void almanacHereReportsEveryPart(GameTestHelper helper) throws CommandSyntaxException {
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(BlockPos.ZERO);
		List<Component> lines = ClimateReport.lines(level, pos);
		helper.assertValueEqual(lines.size(), 8, "lines in the /almanac here report");

		CommandSourceStack source = level.getServer().createCommandSourceStack()
				.withLevel(level).withPosition(Vec3.atCenterOf(pos)).withSuppressedOutput();
		int result = level.getServer().getCommands().getDispatcher().execute("almanac here", source);
		helper.assertValueEqual(result, 1, "result of /almanac here");
		helper.succeed();
	}
}
