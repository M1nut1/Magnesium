package dev.magnesium.mixin.emf.accessor;





import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface MinecraftClientAccessor {







    @Accessor
    float getPausePartialTick();

}
