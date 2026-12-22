package dev.magnesium.mixin.client.load;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.font.GlyphProvider;
import dev.magnesium.client.FontProviders;
import it.unimi.dsi.fastutil.ints.IntConsumer;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.Util;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * A ogni ricarica vanilla misura tutti i 65 mila caratteri di ogni font, bloccando il gioco. Quelle misure servono
 * solo al testo "offuscato" che cambia lettere a caso: si preparano in un altro thread.
 */
@Mixin(FontSet.class)
public abstract class FontSetMixin {
	@Unique
	private CompletableFuture<?> magnesium$widths;

	@Unique
	private void magnesium$finishWidths() {
		if (magnesium$widths != null) {
			magnesium$widths.join();
			magnesium$widths = null;
		}
	}

	@Inject(method = "reload", at = @At("HEAD"))
	private void magnesium$beforeReload(CallbackInfo ci) {
		magnesium$finishWidths();
	}

	@WrapOperation(method = "reload", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/ints/IntSet;forEach(Lit/unimi/dsi/fastutil/ints/IntConsumer;)V", remap = false))
	private void magnesium$later(IntSet characters, IntConsumer measure, Operation<Void> original, @Local(argsOnly = true) List<GlyphProvider> providers) {
		if (FontProviders.areSimple(providers)) magnesium$widths = CompletableFuture.runAsync(() -> original.call(characters, measure), Util.backgroundExecutor());
		else original.call(characters, measure);
	}

	/** Vanilla toglie i font di cui non si usa nessun carattere. Tenerli non cambia niente: rispondono comunque dopo gli altri. */
	@WrapOperation(method = "reload", at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;filter(Ljava/util/function/Predicate;)Ljava/util/stream/Stream;", remap = false))
	private Stream<GlyphProvider> magnesium$keepAll(Stream<GlyphProvider> all, Predicate<GlyphProvider> used, Operation<Stream<GlyphProvider>> original) {
		return magnesium$widths != null ? all : original.call(all, used);
	}

	@Inject(method = "getRandomGlyph", at = @At("HEAD"))
	private void magnesium$beforeRandom(GlyphInfo glyph, CallbackInfoReturnable<BakedGlyph> cir) {
		magnesium$finishWidths();
	}
}
