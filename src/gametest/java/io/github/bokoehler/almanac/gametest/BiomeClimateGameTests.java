package io.github.bokoehler.almanac.gametest;

import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.climate.BiomeClassifier;
import io.github.bokoehler.almanac.climate.ClimateProfile;
import io.github.bokoehler.almanac.climate.ClimateZone;
import io.github.bokoehler.almanac.world.BiomeClimateTable;
import io.github.bokoehler.almanac.world.BiomeClimates;
import io.github.bokoehler.almanac.world.BiomeClimatesPayload;
import io.github.bokoehler.almanac.world.BiomeFactsReader;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Server-side tests for biome climate profiles. None of them change shared state, so they can run in parallel. */
public class BiomeClimateGameTests {
	/**
	 * Vanilla biomes whose hand-tuned zone deliberately differs from what the classifier would pick from
	 * their data and tags alone. Anything else disagreeing means the classifier or a profile drifted.
	 */
	private static final Set<String> HAND_TUNED_ZONES = Set.of(
			"bamboo_jungle",   // tagged as a jungle (tropical); bamboo forests have a monsoon climate
			"mangrove_swamp"); // vanilla gives it a plain swamp's temperature (temperate); mangroves are tropical

	@GameTest
	public void everyBiomeHasAProfile(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		BiomeClimateTable table = BiomeClimates.serverTable();
		helper.assertTrue(table != null, "the server should have built its biome table at startup");

		HolderLookup.RegistryLookup<Biome> biomes = server.registryAccess().lookupOrThrow(Registries.BIOME);
		helper.assertValueEqual(table.size(), (int) biomes.listElements().count(), "profiles in the table vs biomes in the registry");
		biomes.listElements().filter(biome -> biome.is(BiomeTags.IS_OVERWORLD)).forEach(biome ->
				helper.assertTrue(table.fromData().contains(biome.key()), biome.key().identifier() + " should use its bundled profile"));
		helper.assertValueEqual(table.fromData().size(), 56, "bundled profiles in use");

		ClimateProfile plains = table.get(Biomes.PLAINS);
		helper.assertValueEqual(plains, ClimateProfile.of(ClimateZone.TEMPERATE, 13.0, 0.4), "plains profile");
		helper.assertValueEqual(BiomeClimates.profile(helper.getLevel(), biomes.getOrThrow(Biomes.PLAINS)), plains, "lookup through the level");

		ClimateProfile nether = table.get(Biomes.NETHER_WASTES);
		helper.assertValueEqual(nether.seasonalAmplitude(), 0.0, "nether seasons");
		helper.assertValueEqual(table.get(Biomes.THE_END).zone(), ClimateZone.POLAR, "the End's zone");
		helper.succeed();
	}

	@GameTest
	public void theClassifierAgreesWithTheHandTunedProfiles(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		BiomeClimateTable table = BiomeClimates.serverTable();
		Map<String, String> disagreements = new TreeMap<>();
		server.registryAccess().lookupOrThrow(Registries.BIOME).listElements()
				.filter(biome -> table.fromData().contains(biome.key()))
				.forEach(biome -> {
					ClimateZone auto = BiomeClassifier.classify(BiomeFactsReader.read(biome, server.registryAccess())).zone();
					ClimateZone tuned = table.get(biome.key()).zone();
					if (auto != tuned) {
						disagreements.put(biome.key().identifier().getPath(), auto.id() + " -> " + tuned.id());
					}
				});
		Almanac.LOGGER.info("Classifier vs bundled profiles: {} of {} zones differ: {}", disagreements.size(), table.fromData().size(), disagreements);
		helper.assertValueEqual(disagreements.keySet(), HAND_TUNED_ZONES, "biomes whose classified zone differs from the bundled one");
		helper.succeed();
	}

	@GameTest
	public void theTableSurvivesTheNetwork(GameTestHelper helper) {
		BiomeClimatesPayload payload = new BiomeClimatesPayload(BiomeClimates.serverTable().profiles(), BiomeClimates.serverTable().thinWater());
		ByteBuf buffer = Unpooled.buffer();
		BiomeClimatesPayload.CODEC.encode(buffer, payload);
		int bytes = buffer.readableBytes();
		BiomeClimatesPayload decoded = BiomeClimatesPayload.CODEC.decode(buffer);
		helper.assertValueEqual(decoded, payload, "biome table after a network round trip");
		helper.assertValueEqual(buffer.readableBytes(), 0, "bytes left over after decoding");
		Almanac.LOGGER.info("Biome table payload: {} biomes in {} bytes", payload.profiles().size(), bytes);
		helper.succeed();
	}

}
