package io.github.bokoehler.almanac.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.bokoehler.almanac.world.SeasonalPrecipitation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Draws and plays rain or snow by Almanac's temperature, the same as the server decides. */
@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
	@WrapOperation(
			method = "getPrecipitationAt",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
	private Biome.Precipitation almanac$seasonalPrecipitation(Biome biome, BlockPos pos, int seaLevel, Operation<Biome.Precipitation> original) {
		return SeasonalPrecipitation.adjust((ClientLevel) (Object) this, biome, pos, original.call(biome, pos, seaLevel));
	}
}
