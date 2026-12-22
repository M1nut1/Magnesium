package dev.magnesium.mixin.common;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Il canale creato da MCreator obbliga l'altro lato ad avere la mod, ma Magnesium non manda pacchetti.
 * Cosi' si entra nei server senza Magnesium, e nei server con Magnesium si entra senza averlo.
 */
@Mixin(targets = "net.mcreator.magnesium.MagnesiumMod", remap = false)
public class OptionalChannelMixin {
	@WrapOperation(method = "<clinit>", require = 0, remap = false, at = @At(value = "INVOKE", remap = false,
			target = "Lnet/minecraftforge/network/NetworkRegistry;newSimpleChannel(Lnet/minecraft/resources/ResourceLocation;Ljava/util/function/Supplier;Ljava/util/function/Predicate;Ljava/util/function/Predicate;)Lnet/minecraftforge/network/simple/SimpleChannel;"))
	private static SimpleChannel magnesium$optional(ResourceLocation name, Supplier<String> version, Predicate<String> client, Predicate<String> server, Operation<SimpleChannel> original) {
		Predicate<String> any = NetworkRegistry.acceptMissingOr(version.get());
		return original.call(name, version, any, any);
	}
}
