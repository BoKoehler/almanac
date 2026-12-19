package io.github.bokoehler.almanac.world;

import com.google.gson.JsonParseException;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.climate.ProfileOverride;
import net.fabricmc.fabric.api.resource.v1.DataResourceLoader;
import net.fabricmc.fabric.api.resource.v1.DataResourceStore;
import net.fabricmc.fabric.api.resource.v1.reloader.SimpleReloadListener;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.StrictJsonParser;

import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Loads biome profiles from {@code data/<namespace>/almanac/biome_profiles/<biome>.json}. The file's
 * namespace and path name the biome it describes: {@code data/minecraft/almanac/biome_profiles/plains.json}
 * is the profile for {@code minecraft:plains}. Higher datapacks replace lower ones file by file, as
 * Unlike most vanilla data, files for the same biome merge field by field: a datapack's file overrides
 * only the fields it sets. A broken file is ignored (with an error in the log) and the packs below it
 * still apply.
 *
 * <p>The loaded files go into the server's Fabric data store, so a world-creation preview reload never
 * leaks into the running server. {@link BiomeClimates} turns them into the biome table once the biome
 * tags are bound.
 */
public final class BiomeProfileLoader extends SimpleReloadListener<Map<Identifier, ProfileOverride>> {
	public static final Identifier ID = Almanac.id("biome_profiles");
	public static final DataResourceStore.Key<Map<Identifier, ProfileOverride>> KEY = new DataResourceStore.Key<>();
	private static final FileToIdConverter LISTER = FileToIdConverter.json("almanac/biome_profiles");

	public static void register() {
		DataResourceLoader.get().registerReloadListener(ID, registries -> new BiomeProfileLoader());
	}

	@Override
	protected Map<Identifier, ProfileOverride> prepare(SharedState state) {
		Map<Identifier, ProfileOverride> result = new HashMap<>();
		for (Map.Entry<Identifier, List<Resource>> entry : LISTER.listMatchingResourceStacks(state.resourceManager()).entrySet()) {
			Identifier biome = LISTER.fileToId(entry.getKey());
			// The stack runs from the lowest pack to the highest. Each pack's file overrides only the fields
			// it sets, so a datapack can change one value of Almanac's profile without repeating the rest.
			// A broken file is skipped and the packs below it still count.
			ProfileOverride merged = null;
			for (Resource resource : entry.getValue()) {
				Optional<ProfileOverride> profile = read(biome, resource);
				if (profile.isPresent()) {
					merged = merged == null ? profile.get() : profile.get().over(merged);
				}
			}
			if (merged != null) {
				result.put(biome, merged);
			}
		}
		return Map.copyOf(result);
	}

	private static Optional<ProfileOverride> read(Identifier biome, Resource resource) {
		try (Reader reader = resource.openAsReader()) {
			DataResult<ProfileOverride> result = ProfileOverrideCodec.CODEC.parse(JsonOps.INSTANCE, StrictJsonParser.parse(reader));
			result.ifError(error -> Almanac.LOGGER.error("Biome profile for {} in pack '{}' is invalid and was ignored: {}",
					biome, resource.sourcePackId(), error.message()));
			return result.result();
		} catch (JsonParseException | IllegalArgumentException | IOException e) {
			Almanac.LOGGER.error("Biome profile for {} in pack '{}' isn't valid JSON and was ignored: {}",
					biome, resource.sourcePackId(), e.getMessage());
			return Optional.empty();
		}
	}

	@Override
	protected void apply(Map<Identifier, ProfileOverride> prepared, SharedState state) {
		state.get(DataResourceLoader.DATA_RESOURCE_STORE_KEY).put(KEY, prepared);
	}
}
