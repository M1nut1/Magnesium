package dev.magnesium.mixin.emf.accessor;

import org.spongepowered.asm.mixin.Mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import org.spongepowered.asm.mixin.gen.Accessor;

/// Used to re-wrap a replacement vertex consumer with the same first consumer (usually glint), see EMFModelPart.testForBuildingException()
@Mixin(VertexMultiConsumer.Double.class)
public interface VertexMultiConsumerDoubleAccessor {
    @Accessor("first")
    VertexConsumer emf$getFirst();
}





