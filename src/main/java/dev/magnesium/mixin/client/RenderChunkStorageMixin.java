package dev.magnesium.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.magnesium.client.SectionList;
import dev.magnesium.natives.Natives;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.LinkedHashSet;

@Mixin(targets = "net.minecraft.client.renderer.LevelRenderer$RenderChunkStorage")
public abstract class RenderChunkStorageMixin {
	@WrapOperation(method = "<init>", at = @At(value = "NEW", target = "(I)Ljava/util/LinkedHashSet;", remap = false))
	private LinkedHashSet<?> magnesium$list(int size, Operation<LinkedHashSet<?>> original) {
		return Natives.AVAILABLE ? new SectionList<>(size) : original.call(size);
	}
}
