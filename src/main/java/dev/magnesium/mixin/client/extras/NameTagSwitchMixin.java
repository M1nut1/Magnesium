package dev.magnesium.mixin.client.extras;

import dev.magnesium.client.options.Extra;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public abstract class NameTagSwitchMixin {
	@Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true)
	private void magnesium$hide(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
		if (Extra.NAME_TAGS.isOff() && entity instanceof Player) cir.setReturnValue(false);
	}
}
