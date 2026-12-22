package dev.magnesium.mixin.client.load;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.font.GlyphProvider;
import dev.magnesium.client.FontProviders;
import it.unimi.dsi.fastutil.ints.IntConsumer;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.client.gui.font.FontManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** Vanilla chiede ogni carattere una volta, e butta la risposta, per preparare i font che lo fanno con calma. I suoi sono gia' pronti. */
@Mixin(FontManager.class)
public abstract class FontManagerMixin {
	@WrapOperation(method = "finalizeProviderLoading", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/ints/IntSet;forEach(Lit/unimi/dsi/fastutil/ints/IntConsumer;)V", remap = false))
	private void magnesium$alreadyLoaded(IntSet characters, IntConsumer ask, Operation<Void> original, @Local(argsOnly = true) List<GlyphProvider> providers) {
		if (!FontProviders.areSimple(providers)) original.call(characters, ask);
	}
}
