package dev.magnesium.shaders.shaderpack;

import dev.magnesium.shaders.gl.texture.InternalTextureFormat;
import dev.magnesium.shaders.gl.texture.PixelFormat;
import dev.magnesium.shaders.gl.texture.PixelType;
import dev.magnesium.shaders.gl.texture.TextureType;

public record ImageInformation(String name, String samplerName, TextureType target, PixelFormat format,
							   InternalTextureFormat internalTextureFormat,
							   PixelType type, int width, int height, int depth, boolean clear, boolean isRelative,
							   float relativeWidth, float relativeHeight) {
}
