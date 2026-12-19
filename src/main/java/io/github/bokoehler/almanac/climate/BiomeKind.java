package io.github.bokoehler.almanac.climate;

/**
 * What a biome is, as far as climate goes. The game side reads these from biome tags (vanilla
 * {@code #minecraft:is_*} and the conventional {@code #c:is_*} tags most biome mods use), so modded
 * biomes are classified without any setup.
 */
public enum BiomeKind {
	NETHER, END, CAVE,
	OCEAN, DEEP_OCEAN, BEACH, STONY_SHORE, RIVER, MUSHROOM,
	MOUNTAIN, PEAK, SLOPE, WINDSWEPT, PLATEAU, HILL,
	JUNGLE, SAVANNA, DESERT, BADLANDS, SWAMP, TAIGA,
	SNOWY, ICY,
	HOT, COLD, WET, DRY
}
