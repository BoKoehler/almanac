package io.github.bokoehler.almanac.world;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.climate.BiomeFacts;
import io.github.bokoehler.almanac.climate.BiomeKind;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBiomeTags;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/**
 * Reads what a biome's data and tags say about its climate.
 *
 * <p>Vanilla keeps downfall and the temperature modifier in a private record, so they are read by
 * encoding the biome with its public {@code Biome.NETWORK_CODEC}: the same values a datapack writes in
 * the biome's JSON. This needs no mixin and runs once per biome when the server starts or reloads.
 */
public final class BiomeFactsReader {
	private static final Map<BiomeKind, List<TagKey<Biome>>> TAGS = Map.ofEntries(
			Map.entry(BiomeKind.NETHER, List.of(BiomeTags.IS_NETHER, ConventionalBiomeTags.IS_NETHER)),
			Map.entry(BiomeKind.END, List.of(BiomeTags.IS_END, ConventionalBiomeTags.IS_END)),
			Map.entry(BiomeKind.CAVE, List.of(ConventionalBiomeTags.IS_CAVE, ConventionalBiomeTags.IS_UNDERGROUND)),
			Map.entry(BiomeKind.OCEAN, List.of(BiomeTags.IS_OCEAN, ConventionalBiomeTags.IS_OCEAN, ConventionalBiomeTags.IS_SHALLOW_OCEAN)),
			Map.entry(BiomeKind.DEEP_OCEAN, List.of(BiomeTags.IS_DEEP_OCEAN, ConventionalBiomeTags.IS_DEEP_OCEAN)),
			Map.entry(BiomeKind.BEACH, List.of(BiomeTags.IS_BEACH, ConventionalBiomeTags.IS_BEACH)),
			Map.entry(BiomeKind.STONY_SHORE, List.of(ConventionalBiomeTags.IS_STONY_SHORES)),
			Map.entry(BiomeKind.RIVER, List.of(BiomeTags.IS_RIVER, ConventionalBiomeTags.IS_RIVER)),
			Map.entry(BiomeKind.MUSHROOM, List.of(ConventionalBiomeTags.IS_MUSHROOM)),
			Map.entry(BiomeKind.MOUNTAIN, List.of(BiomeTags.IS_MOUNTAIN, ConventionalBiomeTags.IS_MOUNTAIN)),
			Map.entry(BiomeKind.PEAK, List.of(ConventionalBiomeTags.IS_MOUNTAIN_PEAK)),
			Map.entry(BiomeKind.SLOPE, List.of(ConventionalBiomeTags.IS_MOUNTAIN_SLOPE)),
			Map.entry(BiomeKind.WINDSWEPT, List.of(ConventionalBiomeTags.IS_WINDSWEPT)),
			Map.entry(BiomeKind.PLATEAU, List.of(ConventionalBiomeTags.IS_PLATEAU)),
			Map.entry(BiomeKind.HILL, List.of(BiomeTags.IS_HILL, ConventionalBiomeTags.IS_HILL)),
			Map.entry(BiomeKind.JUNGLE, List.of(BiomeTags.IS_JUNGLE, ConventionalBiomeTags.IS_JUNGLE)),
			Map.entry(BiomeKind.SAVANNA, List.of(BiomeTags.IS_SAVANNA, ConventionalBiomeTags.IS_SAVANNA)),
			Map.entry(BiomeKind.DESERT, List.of(ConventionalBiomeTags.IS_DESERT)),
			Map.entry(BiomeKind.BADLANDS, List.of(BiomeTags.IS_BADLANDS, ConventionalBiomeTags.IS_BADLANDS)),
			Map.entry(BiomeKind.SWAMP, List.of(ConventionalBiomeTags.IS_SWAMP)),
			Map.entry(BiomeKind.TAIGA, List.of(BiomeTags.IS_TAIGA, ConventionalBiomeTags.IS_TAIGA)),
			Map.entry(BiomeKind.SNOWY, List.of(ConventionalBiomeTags.IS_SNOWY, ConventionalBiomeTags.IS_SNOWY_PLAINS)),
			Map.entry(BiomeKind.ICY, List.of(ConventionalBiomeTags.IS_ICY, ConventionalBiomeTags.IS_AQUATIC_ICY)),
			Map.entry(BiomeKind.HOT, List.of(ConventionalBiomeTags.IS_HOT)),
			Map.entry(BiomeKind.COLD, List.of(ConventionalBiomeTags.IS_COLD)),
			Map.entry(BiomeKind.WET, List.of(ConventionalBiomeTags.IS_WET)),
			Map.entry(BiomeKind.DRY, List.of(ConventionalBiomeTags.IS_DRY)));

	private BiomeFactsReader() {
	}

	public static BiomeFacts read(Holder<Biome> holder, HolderLookup.Provider registries) {
		Biome biome = holder.value();
		double downfall = 0.5;
		boolean frozen = false;
		try {
			JsonElement encoded = Biome.NETWORK_CODEC
					.encodeStart(registries.createSerializationContext(JsonOps.INSTANCE), biome)
					.getOrThrow();
			JsonObject json = encoded.getAsJsonObject();
			if (json.has("downfall")) {
				downfall = json.get("downfall").getAsDouble();
			}
			frozen = json.has("temperature_modifier") && "frozen".equals(json.get("temperature_modifier").getAsString());
		} catch (RuntimeException e) {
			Almanac.LOGGER.warn("Couldn't read the downfall of biome {}; assuming 0.5: {}", name(holder), e.getMessage());
		}

		EnumSet<BiomeKind> kinds = EnumSet.noneOf(BiomeKind.class);
		for (Map.Entry<BiomeKind, List<TagKey<Biome>>> entry : TAGS.entrySet()) {
			for (TagKey<Biome> tag : entry.getValue()) {
				if (holder.is(tag)) {
					kinds.add(entry.getKey());
					break;
				}
			}
		}
		return new BiomeFacts(biome.getBaseTemperature(), downfall, biome.hasPrecipitation(), frozen, kinds);
	}

	static String name(Holder<Biome> holder) {
		return holder.unwrapKey().map(key -> key.identifier().toString()).orElse("(unregistered biome)");
	}
}
