package dev.magnesium.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Il colore del cielo e' una media su 216 biomi, e in un fotogramma lo chiedono in piu' punti (cielo, nebbia, shader)
 * con gli stessi numeri: si calcola una volta.
 */
@Mixin(ClientLevel.class)
public abstract class SkyColorMixin {
	@Unique
	private Vec3 magnesium$skyAt, magnesium$sky;
	@Unique
	private float magnesium$skyPartial;
	@Unique
	private long magnesium$skyTick;
	@Unique
	private int magnesium$skyFlash;

	@WrapMethod(method = "getSkyColor")
	private Vec3 magnesium$sameFrame(Vec3 pos, float partialTick, Operation<Vec3> original) {
		if (!RenderSystem.isOnRenderThread()) return original.call(pos, partialTick);
		ClientLevel self = (ClientLevel) (Object) this;
		long tick = self.getGameTime();
		int flash = self.getSkyFlashTime();
		if (magnesium$sky == null || magnesium$skyTick != tick || magnesium$skyPartial != partialTick || magnesium$skyFlash != flash || !pos.equals(magnesium$skyAt)) {
			magnesium$sky = original.call(pos, partialTick);
			magnesium$skyAt = pos;
			magnesium$skyPartial = partialTick;
			magnesium$skyTick = tick;
			magnesium$skyFlash = flash;
		}
		return magnesium$sky;
	}
}
