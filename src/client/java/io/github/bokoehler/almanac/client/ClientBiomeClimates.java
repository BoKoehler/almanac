package io.github.bokoehler.almanac.client;

import io.github.bokoehler.almanac.world.BiomeClimateTable;
import io.github.bokoehler.almanac.world.BiomeClimates;
import io.github.bokoehler.almanac.world.BiomeClimatesPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Receives the server's biome climate table and forgets it on disconnect. */
final class ClientBiomeClimates {
	private ClientBiomeClimates() {
	}

	static void register() {
		ClientConfigurationNetworking.registerGlobalReceiver(BiomeClimatesPayload.TYPE,
				(payload, context) -> BiomeClimates.setClientTable(BiomeClimateTable.received(payload.profiles(), payload.thinWater())));
		ClientPlayNetworking.registerGlobalReceiver(BiomeClimatesPayload.TYPE,
				(payload, context) -> BiomeClimates.setClientTable(BiomeClimateTable.received(payload.profiles(), payload.thinWater())));
		ClientConfigurationConnectionEvents.INIT.register((listener, client) -> BiomeClimates.setClientTable(null));
		ClientConfigurationConnectionEvents.DISCONNECT.register((listener, client) -> BiomeClimates.setClientTable(null));
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> BiomeClimates.setClientTable(null));
	}
}
