package dev.magnesium.mixin.shaders.vertices.block_rendering;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.magnesium.shaders.shaderpack.materialmap.WorldRenderingSettings;
import dev.magnesium.shaders.vertices.BlockSensitiveBufferBuilder;
import dev.magnesium.shaders.vertices.ExtendedDataHelper;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.client.model.data.ModelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Dice allo shader quale blocco sta arrivando. */
@Mixin(targets = "net.minecraft.client.renderer.chunk.ChunkRenderDispatcher$RenderChunk$RebuildTask", priority = 999)
public class MixinChunkRebuildTask {
	/** Letta qui, sul thread principale, e non da quelli che costruiscono i chunk. */
	@Unique
	private final Object2IntMap<BlockState> iris$blockStateIds = WorldRenderingSettings.INSTANCE.getBlockStateIds();

	@Unique
	private short iris$blockId(BlockState state) {
		return iris$blockStateIds == null ? -1 : (short) iris$blockStateIds.getOrDefault(state, -1);
	}

	@WrapOperation(method = "compile", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/BlockRenderDispatcher;renderLiquid(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/BlockAndTintGetter;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)V"))
	private void iris$liquid(BlockRenderDispatcher renderer, BlockPos pos, BlockAndTintGetter level, VertexConsumer buffer, BlockState state, FluidState fluid, Operation<Void> original) {
		if (!(buffer instanceof BlockSensitiveBufferBuilder builder)) {
			original.call(renderer, pos, level, buffer, state, fluid);
			return;
		}
		// Tutti i fluidi hanno tipo 1, come in Minecraft 1.7
		builder.beginBlock(iris$blockId(fluid.createLegacyBlock()), ExtendedDataHelper.FLUID_RENDER_TYPE, pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
		original.call(renderer, pos, level, buffer, state, fluid);
		builder.endBlock();
	}

	@WrapOperation(method = "compile", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/BlockRenderDispatcher;renderBatched(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/BlockAndTintGetter;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLnet/minecraft/util/RandomSource;Lnet/minecraftforge/client/model/data/ModelData;Lnet/minecraft/client/renderer/RenderType;)V"))
	private void iris$block(BlockRenderDispatcher renderer, BlockState state, BlockPos pos, BlockAndTintGetter level, PoseStack pose, VertexConsumer buffer, boolean checkSides, RandomSource random, ModelData data, RenderType layer, Operation<Void> original) {
		if (!(buffer instanceof BlockSensitiveBufferBuilder builder)) {
			original.call(renderer, state, pos, level, pose, buffer, checkSides, random, data, layer);
			return;
		}
		builder.beginBlock(iris$blockId(state), ExtendedDataHelper.BLOCK_RENDER_TYPE, pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
		original.call(renderer, state, pos, level, pose, buffer, checkSides, random, data, layer);
		builder.endBlock();
	}
}
