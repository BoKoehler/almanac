package io.github.bokoehler.almanac.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.bokoehler.almanac.world.YearTimeline;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.level.Level;
import net.minecraft.world.timeline.Timeline;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Timelines on Almanac's year clock apply only while the year timeline is on (see {@link YearTimeline}).
 * Runs for server and client levels; world generation never builds these layers.
 */
@Mixin(EnvironmentAttributeSystem.class)
abstract class EnvironmentAttributeSystemMixin {
	@WrapOperation(
			method = "addDynamicLayers(Lnet/minecraft/world/attribute/EnvironmentAttributeSystem$Builder;Lnet/minecraft/world/level/Level;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/core/HolderSet;forEach(Ljava/util/function/Consumer;)V"))
	private static void almanac$switchableYearTimelines(
			HolderSet<Timeline> timelines, Consumer<Holder<Timeline>> addTimelineLayers, Operation<Void> original,
			@Local(argsOnly = true) EnvironmentAttributeSystem.Builder builder, @Local(argsOnly = true) Level level) {
		original.call(timelines, (Consumer<Holder<Timeline>>) timeline -> {
			if (YearTimeline.isOnYearClock(timeline)) {
				YearTimeline.addSwitchableLayers(builder, timeline, level);
			} else {
				addTimelineLayers.accept(timeline);
			}
		});
	}
}
