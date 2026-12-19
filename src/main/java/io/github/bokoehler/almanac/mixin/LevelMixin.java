package io.github.bokoehler.almanac.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.bokoehler.almanac.world.SeasonalPrecipitation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Rain or snow by Almanac's temperature wherever the game asks what is falling on a block. */
@Mixin(Level.class)
abstract class LevelMixin {
	@WrapOperation(
			method = "precipitationAt",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
	private Biome.Precipitation almanac$seasonalPrecipitation(Biome biome, BlockPos pos, int seaLevel, Operation<Biome.Precipitation> original) {
		return SeasonalPrecipitation.adjust((Level) (Object) this, biome, pos, original.call(biome, pos, seaLevel));
	}
}
