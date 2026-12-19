package io.github.bokoehler.almanac.world;

import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.climate.ClimateProfile;
import io.github.bokoehler.almanac.climate.ProfileOverride;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.resource.v1.DataResourceStore;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where every system asks for a biome's climate profile. The server builds its table from biome data,
 * tags and {@code almanac/biome_profiles} files; clients get an exact copy of it, so both sides compute
 * the same temperatures.
 */
public final class BiomeClimates {
	private static volatile BiomeClimateTable serverTable;
	private static volatile BiomeClimateTable clientTable;
	/** Profiles for biomes no table knows, classified on first use. Cleared whenever a table changes. */
	private static final Map<Biome, ClimateProfile> FALLBACK = new ConcurrentHashMap<>();

	private BiomeClimates() {
	}

	public static void register() {
		PayloadTypeRegistry.clientboundConfiguration().register(BiomeClimatesPayload.TYPE, BiomeClimatesPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(BiomeClimatesPayload.TYPE, BiomeClimatesPayload.CODEC);
		BiomeProfileLoader.register();

		ServerLifecycleEvents.SERVER_STARTING.register(BiomeClimates::rebuild);
		ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
			if (success) {
				rebuild(server);
				BiomeClimatesPayload payload = payload();
				for (ServerPlayer player : server.getPlayerList().getPlayers()) {
					if (ServerPlayNetworking.canSend(player, BiomeClimatesPayload.TYPE)) {
						ServerPlayNetworking.send(player, payload);
					}
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			serverTable = null;
			FALLBACK.clear();
		});
		ServerConfigurationConnectionEvents.CONFIGURE.register((listener, server) -> {
			if (serverTable != null && ServerConfigurationNetworking.canSend(listener, BiomeClimatesPayload.TYPE)) {
				ServerConfigurationNetworking.send(listener, payload());
			}
		});
	}

	/** The climate profile of a biome, on either side. Never null. */
	public static ClimateProfile profile(Level level, Holder<Biome> biome) {
		BiomeClimateTable table = level.isClientSide() ? clientTable : serverTable;
		if (table != null) {
			ClimateProfile profile = table.get(biome);
			if (profile != null) {
				return profile;
			}
		}
		return fallback(level.registryAccess(), biome);
	}

	public static BiomeClimateTable serverTable() {
		return serverTable;
	}

	public static BiomeClimateTable clientTable() {
		return clientTable;
	}

	/** Called by the client when the server sends its table, and with {@code null} on disconnect. */
	public static void setClientTable(BiomeClimateTable table) {
		clientTable = table;
		FALLBACK.clear();
	}

	private static void rebuild(MinecraftServer server) {
		long start = System.nanoTime();
		Map<Identifier, ProfileOverride> overrides = ((DataResourceStore) server).getOrThrow(BiomeProfileLoader.KEY);
		BiomeClimateTable table = BiomeClimateTable.build(server.registryAccess(), overrides);
		serverTable = table;
		FALLBACK.clear();
		Almanac.LOGGER.info("Climate profiles ready for {} biomes ({} from data files, {} classified automatically) in {} ms",
				table.size(), table.fromData().size(), table.size() - table.fromData().size(),
				(System.nanoTime() - start) / 1_000_000);
	}

	private static BiomeClimatesPayload payload() {
		return new BiomeClimatesPayload(serverTable.profiles());
	}

	private static ClimateProfile fallback(HolderLookup.Provider registries, Holder<Biome> biome) {
		return FALLBACK.computeIfAbsent(biome.value(), b -> BiomeClimateTable.classify(biome, registries));
	}
}
