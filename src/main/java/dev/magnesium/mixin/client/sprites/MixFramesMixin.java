package dev.magnesium.mixin.client.sprites;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.NativeImage;
import dev.magnesium.client.Toggles;
import dev.magnesium.natives.Natives;
import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** A ogni tick, per ogni texture che sfuma, il gioco mescola pixel per pixel tutti i livelli di dettaglio. */
@Mixin(targets = "net.minecraft.client.renderer.texture.SpriteContents$InterpolationData")
public abstract class MixFramesMixin {
	@Unique
	private static final NativeImage[] MAGNESIUM$NONE = {};

	@Shadow
	@Final
	private NativeImage[] activeFrame;
	@Shadow(aliases = "this$0")
	@Final
	SpriteContents this$0;

	/** Il ciclo sui livelli chiede quanti sono: si fanno tutti qui, e per lui non ne resta nessuno. */
	@ModifyExpressionValue(method = "uploadInterpolatedFrame", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/texture/SpriteContents$InterpolationData;activeFrame:[Lcom/mojang/blaze3d/platform/NativeImage;", args = "array=length"), require = 0)
	private NativeImage[] magnesium$mix(NativeImage[] all, @Local(ordinal = 0) double amount, @Local(index = 9) int from, @Local(index = 10) int to) {
		int levels = all.length;
		if (levels == 0 || !Natives.AVAILABLE || !Toggles.enabled) return all;
		NativeImage[] images = ((FramesAccessor) this$0).magnesium$getImages();
		int width = this$0.width(), height = this$0.height();
		if (images.length < levels) return all;
		for (int i = 0; i < levels; i++) {
			if (images[i].format() != NativeImage.Format.RGBA || ((PixelsAccessor) (Object) images[i]).magnesium$getPixels() == 0
					|| activeFrame[i].format() != NativeImage.Format.RGBA || ((PixelsAccessor) (Object) activeFrame[i]).magnesium$getPixels() == 0
					|| activeFrame[i].getWidth() != Math.max(1, width >> i)) return all;
		}
		int row = images[0].getWidth() / width;
		for (int i = 0; i < levels && width >> i > 0 && height >> i > 0; i++) {
			int stride = images[i].getWidth();
			long pixels = ((PixelsAccessor) (Object) images[i]).magnesium$getPixels();
			long a = pixels + 4L * ((from % row * width >> i) + (long) (from / row * height >> i) * stride);
			long b = pixels + 4L * ((to % row * width >> i) + (long) (to / row * height >> i) * stride);
			Natives.mixFrames(a, b, stride, width >> i, height >> i, amount, ((PixelsAccessor) (Object) activeFrame[i]).magnesium$getPixels());
		}
		return MAGNESIUM$NONE;
	}
}
