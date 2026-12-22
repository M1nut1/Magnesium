package dev.magnesium.mixin.shaders.texture;

import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

@Mixin(targets = "net.minecraft.client.renderer.texture.SpriteContents$AnimatedTexture")
public interface SpriteContentsAnimatedTextureAccessor {
	@Accessor("frames")
	List<?> getFrames();

	@Invoker("uploadFrame")
	void invokeUploadFrame(int x, int y, int frameIndex);
}
