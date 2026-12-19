package io.github.bokoehler.almanac.world;

import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.climate.BiomeClassifier;
import io.github.bokoehler.almanac.climate.BiomeFacts;
import io.github.bokoehler.almanac.climate.ClimateProfile;
import io.github.bokoehler.almanac.climate.ProfileOverride;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The climate profile of every biome in a world. Built once when the server starts and again after
 * {@code /reload}, then sent to every player. Lookups are a hash-map read; the first lookup of each
 * biome object also caches it by identity, so the hot path never allocates.
 */
public final class BiomeClimateTable {
	private final Map<ResourceKey<Biome>, ClimateProfile> profiles;
	private final Set<ResourceKey<Biome>> fromData;
	private final Map<Biome, ClimateProfile> byBiome = new ConcurrentHashMap<>();

	public BiomeClimateTable(Map<ResourceKey<Biome>, ClimateProfile> profiles, Set<ResourceKey<Biome>> fromData) {
		this.profiles = Map.copyOf(profiles);
		this.fromData = Set.copyOf(fromData);
	}

	/** A table received over the network: which entries came from data files is not sent. */
	public static BiomeClimateTable received(Map<ResourceKey<Biome>, ClimateProfile> profiles) {
		return new BiomeClimateTable(profiles, Set.of());
	}

	public static BiomeClimateTable build(HolderLookup.Provider registries, Map<Identifier, ProfileOverride> overrides) {
		Map<ResourceKey<Biome>, ClimateProfile> profiles = new HashMap<>();
		Set<ResourceKey<Biome>> fromData = new HashSet<>();
		Set<Identifier> unused = new HashSet<>(overrides.keySet());

		registries.lookupOrThrow(Registries.BIOME).listElements().forEach(holder -> {
			ResourceKey<Biome> key = holder.key();
			ClimateProfile classified = BiomeClassifier.classify(BiomeFactsReader.read(holder, registries));
			ProfileOverride override = overrides.get(key.identifier());
			if (override != null) {
				profiles.put(key, override.applyTo(classified));
				fromData.add(key);
				unused.remove(key.identifier());
			} else {
				profiles.put(key, classified);
			}
		});

		if (!unused.isEmpty()) {
			// Normal for profiles shipped for optional biome mods that aren't installed.
			Almanac.LOGGER.debug("Biome profiles for biomes that aren't installed were ignored: {}", unused);
		}
		return new BiomeClimateTable(profiles, fromData);
	}

	/** The profile of a biome in this table, or {@code null} if the table doesn't know it. */
	public ClimateProfile get(Holder<Biome> holder) {
		Biome biome = holder.value();
		ClimateProfile cached = byBiome.get(biome);
		if (cached != null) {
			return cached;
		}
		Optional<ResourceKey<Biome>> key = holder.unwrapKey();
		ClimateProfile profile = key.map(profiles::get).orElse(null);
		if (profile != null) {
			byBiome.put(biome, profile);
		}
		return profile;
	}

	public ClimateProfile get(ResourceKey<Biome> key) {
		return profiles.get(key);
	}

	public Map<ResourceKey<Biome>, ClimateProfile> profiles() {
		return profiles;
	}

	/** Biomes whose profile came from a data file rather than the automatic classifier. */
	public Set<ResourceKey<Biome>> fromData() {
		return fromData;
	}

	public int size() {
		return profiles.size();
	}

	/** Classifies one biome that isn't in any table (for example a client on a server without Almanac). */
	static ClimateProfile classify(Holder<Biome> holder, HolderLookup.Provider registries) {
		BiomeFacts facts = BiomeFactsReader.read(holder, registries);
		return BiomeClassifier.classify(facts);
	}
}
