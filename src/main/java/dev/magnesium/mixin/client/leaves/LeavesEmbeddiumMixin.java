package dev.magnesium.mixin.client.leaves;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.magnesium.client.leaves.Leaves;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;

/** Embeddium disegna i blocchi con un suo codice: qui riceve anche il retro delle ultime foglie. */
@Pseudo
@Mixin(targets = "me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer", remap = false)
public abstract class LeavesEmbeddiumMixin {
	@Unique
	private static MethodHandle magnesium$state;

	@ModifyReturnValue(method = "getGeometry", at = @At("RETURN"), require = 0, remap = false)
	private List<BakedQuad> magnesium$backs(List<BakedQuad> quads, @Coerce Object context, Direction side) throws Throwable {
		if (side == null || quads.isEmpty() || Leaves.getMode() != Leaves.Mode.TWO_ENDS) return quads;
		if (magnesium$state == null) {
			magnesium$state = MethodHandles.publicLookup().findVirtual(context.getClass(), "state", MethodType.methodType(BlockState.class)).asType(MethodType.methodType(BlockState.class, Object.class));
		}
		return Leaves.showsBacks((BlockState) magnesium$state.invokeExact(context)) ? Leaves.withBacks(quads) : quads;
	}
}
