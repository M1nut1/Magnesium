package dev.magnesium.mixin.client.extras;

import dev.magnesium.client.options.Extra;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.TerrainParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Le particelle si creano lo stesso, perche' chi le chiede puo' volerne cambiare il colore, ma non si vedono. */
@Mixin(ParticleEngine.class)
public abstract class ParticleSwitchMixin {
	@Inject(method = "add", at = @At("HEAD"), cancellable = true)
	private void magnesium$skip(Particle particle, CallbackInfo ci) {
		if (Extra.PARTICLES.isOff() || Extra.BLOCK_PARTICLES.isOff() && particle instanceof TerrainParticle) ci.cancel();
	}
}
