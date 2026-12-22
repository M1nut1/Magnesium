package dev.magnesium.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.magnesium.client.SectionList;
import dev.magnesium.client.Toggles;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashSet;

@Mixin(LevelRenderer.class)
public abstract class FrustumLevelRendererMixin {
	@Shadow
	@Final
	private ObjectArrayList<?> renderChunksInFrustum;

	/** Il risultato finisce nella lista di vanilla, nello stesso ordine; al suo ciclo non resta niente da fare. */
	@WrapOperation(method = "applyFrustum", at = @At(value = "INVOKE", target = "Ljava/util/LinkedHashSet;iterator()Ljava/util/Iterator;", remap = false))
	@SuppressWarnings("unchecked")
	private Iterator<?> magnesium$cull(LinkedHashSet<?> sections, Operation<Iterator<?>> original, @Local(argsOnly = true) Frustum frustum) {
		if (!Toggles.enabled || !(sections instanceof SectionList<?> list)) return original.call(sections);
		FrustumAccessor view = (FrustumAccessor) frustum;
		((SectionList<Object>) list).cull(view.magnesium$getMatrix(), view.magnesium$getCamX(), view.magnesium$getCamY(), view.magnesium$getCamZ(), (ObjectArrayList<Object>) renderChunksInFrustum);
		return Collections.emptyIterator();
	}
}
