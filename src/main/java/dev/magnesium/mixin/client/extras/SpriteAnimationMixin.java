package dev.magnesium.mixin.client.extras;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.magnesium.client.options.ExtraEffects;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TextureAtlasSprite.class)
public abstract class SpriteAnimationMixin {
	@Shadow
	@Final
	private SpriteContents contents;

	@ModifyReturnValue(method = "createTicker", at = @At("RETURN"))
	private TextureAtlasSprite.Ticker magnesium$switchable(TextureAtlasSprite.Ticker ticker) {
		return ExtraEffects.wrap(ticker, contents.name());
	}
}
