package dev.magnesium.mixin.client.extras;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.magnesium.client.options.Extra;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Solo la nebbia in lontananza: sott'acqua, nella lava e con la cecita' resta com'e'. */
@Mixin(value = FogRenderer.class, priority = 1500)
public abstract class FogSwitchMixin {
	@Inject(method = "setupFog", at = @At("TAIL"))
	private static void magnesium$off(Camera camera, FogRenderer.FogMode mode, float distance, boolean thick, float partialTick, CallbackInfo ci) {
		if (Extra.FOG.isOn() || mode != FogRenderer.FogMode.FOG_TERRAIN || camera.getFluidInCamera() != FogType.NONE) return;
		if (camera.getEntity() instanceof LivingEntity entity && (entity.hasEffect(MobEffects.BLINDNESS) || entity.hasEffect(MobEffects.DARKNESS))) return;
		RenderSystem.setShaderFogStart(1e7F);
		RenderSystem.setShaderFogEnd(2e7F);
	}
}
