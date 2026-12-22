package dev.magnesium.shaders.shaderpack;

import dev.magnesium.shaders.gl.buffer.ShaderStorageBufferHolder;
import dev.magnesium.shaders.shaderpack.properties.IndirectPointer;

public record FilledIndirectPointer(int buffer, long offset) {
	public static FilledIndirectPointer basedOff(ShaderStorageBufferHolder holder, IndirectPointer pointer) {
		if (pointer == null || holder == null) return null;

		return new FilledIndirectPointer(holder.getBufferIndex(pointer.buffer()), pointer.offset());
	}
}
