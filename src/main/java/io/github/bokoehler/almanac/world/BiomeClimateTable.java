package io.github.bokoehler.almanac.world;

import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.climate.BiomeClassifier;
import io.github.bokoehler.almanac.climate.BiomeFacts;
import io.github.bokoehler.almanac.climate.BiomeKind;
import io.github.bokoehler.almanac.climate.ClimateProfile;
import io.github.bokoehler.almanac.climate.ProfileOverride;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

import org.jspecify.annotations.Nullable;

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
	private final Set<ResourceKey<Biome>> thinWater;
	private final Map<Biome, Entry> byBiome = new ConcurrentHashMap<>();

	/**
	 * One biome's climate.
	 *
	 * @param thinWater a river, beach or stony shore: a thin strip whose rain or snow follows the land
	 *                  beside it when that is colder (see {@link SeasonalPrecipitation})
	 */
	public record Entry(ClimateProfile profile, boolean thinWater) {
	}

	public BiomeClimateTable(Map<ResourceKey<Biome>, ClimateProfile> profiles, Set<ResourceKey<Biome>> fromData,
			Set<ResourceKey<Biome>> thinWater) {
		this.profiles = Map.copyOf(profiles);
		this.fromData = Set.copyOf(fromData);
		this.thinWater = Set.copyOf(thinWater);
	}

	/** A table received over the network: which entries came from data files is not sent. */
	public static BiomeClimateTable received(Map<ResourceKey<Biome>, ClimateProfile> profiles, Set<ResourceKey<Biome>> thinWater) {
		return new BiomeClimateTable(profiles, Set.of(), thinWater);
	}

	/** Rivers, beaches and stony shores, going by their tags. */
	static boolean isThinWater(BiomeFacts facts) {
		return facts.is(BiomeKind.RIVER) || facts.is(BiomeKind.BEACH) || facts.is(BiomeKind.STONY_SHORE);
	}

	public static BiomeClimateTable build(HolderLookup.Provider registries, Map<Identifier, ProfileOverride> overrides) {
		Map<ResourceKey<Biome>, ClimateProfile> profiles = new HashMap<>();
		Set<ResourceKey<Biome>> fromData = new HashSet<>();
		Set<ResourceKey<Biome>> thinWater = new HashSet<>();
		Set<Identifier> unused = new HashSet<>(overrides.keySet());

		registries.lookupOrThrow(Registries.BIOME).listElements().forEach(holder -> {
			ResourceKey<Biome> key = holder.key();
			BiomeFacts facts = BiomeFactsReader.read(holder, registries);
			if (isThinWater(facts)) {
				thinWater.add(key);
			}
			ClimateProfile classified = BiomeClassifier.classify(facts);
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
		return new BiomeClimateTable(profiles, fromData, thinWater);
	}

	/** The profile of a biome in this table, or {@code null} if the table doesn't know it. */
	public @Nullable ClimateProfile get(Holder<Biome> holder) {
		Entry entry = entry(holder);
		return entry == null ? null : entry.profile();
	}

	/** The climate of a biome in this table, or {@code null} if the table doesn't know it. */
	public @Nullable Entry entry(Holder<Biome> holder) {
		Biome biome = holder.value();
		Entry cached = byBiome.get(biome);
		if (cached != null) {
			return cached;
		}
		Optional<ResourceKey<Biome>> key = holder.unwrapKey();
		ClimateProfile profile = key.map(profiles::get).orElse(null);
		if (profile == null) {
			return null;
		}
		Entry entry = new Entry(profile, thinWater.contains(key.get()));
		byBiome.put(biome, entry);
		return entry;
	}

	/** The climate of a biome object looked up before, or {@code null}. The fastest lookup. */
	public @Nullable Entry cached(Biome biome) {
		return byBiome.get(biome);
	}

	public ClimateProfile get(ResourceKey<Biome> key) {
		return profiles.get(key);
	}

	public Map<ResourceKey<Biome>, ClimateProfile> profiles() {
		return profiles;
	}

	/** Rivers, beaches and stony shores. */
	public Set<ResourceKey<Biome>> thinWater() {
		return thinWater;
	}

	/** Biomes whose profile came from a data file rather than the automatic classifier. */
	public Set<ResourceKey<Biome>> fromData() {
		return fromData;
	}

	public int size() {
		return profiles.size();
	}

	/** Classifies one biome that isn't in any table (for example a client on a server without Almanac). */
	static Entry classify(Holder<Biome> holder, HolderLookup.Provider registries) {
		BiomeFacts facts = BiomeFactsReader.read(holder, registries);
		return new Entry(BiomeClassifier.classify(facts), isThinWater(facts));
	}
}
