package dev.magnesium.shaders.texture.format;

import dev.magnesium.shaders.texture.mipmap.ChannelMipmapGenerator;
import dev.magnesium.shaders.texture.mipmap.CustomMipmapGenerator;
import dev.magnesium.shaders.texture.mipmap.DiscreteBlendFunction;
import dev.magnesium.shaders.texture.mipmap.LinearBlendFunction;
import dev.magnesium.shaders.texture.pbr.PBRType;

import java.util.Objects;

public record LabPBRTextureFormat(String name, String version) implements TextureFormat {
	public static final ChannelMipmapGenerator SPECULAR_MIPMAP_GENERATOR = new ChannelMipmapGenerator(
		LinearBlendFunction.INSTANCE,
		new DiscreteBlendFunction(v -> v < 230 ? 0 : v - 229),
		new DiscreteBlendFunction(v -> v < 65 ? 0 : 1),
		new DiscreteBlendFunction(v -> v < 255 ? 0 : 1)
	);


	@Override
	public boolean canInterpolateValues(PBRType pbrType) {
		return pbrType != PBRType.SPECULAR;
	}

	@Override
	public CustomMipmapGenerator getMipmapGenerator(PBRType pbrType) {
		if (pbrType == PBRType.SPECULAR) {
			return SPECULAR_MIPMAP_GENERATOR;
		}
		return null;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		LabPBRTextureFormat other = (LabPBRTextureFormat) obj;
		return Objects.equals(name, other.name) && Objects.equals(version, other.version);
	}
}
