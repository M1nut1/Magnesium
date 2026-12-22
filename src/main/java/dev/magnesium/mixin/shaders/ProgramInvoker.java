package dev.magnesium.mixin.shaders;

import com.mojang.blaze3d.shaders.Program;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Program.class)
public interface ProgramInvoker {
	@Invoker("getId")
	int iris$getId();
}
