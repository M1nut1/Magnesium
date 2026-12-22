package dev.magnesium.mixin.server.tick;

import dev.magnesium.common.ChangedChunk;
import net.minecraft.server.level.ChunkHolder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.BitSet;

@Mixin(ChunkHolder.class)
public abstract class ChunkHolderMixin implements ChangedChunk {
	@Shadow
	private boolean hasChangedSections;
	@Shadow
	@Final
	private BitSet blockChangedLightSectionFilter;
	@Shadow
	@Final
	private BitSet skyChangedLightSectionFilter;
	@Shadow
	@Final
	private ChunkHolder.PlayerProvider playerProvider;

	/** Gia' nell'elenco di chi ha qualcosa da inviare. */
	@Unique
	private boolean magnesium$listed;

	@Inject(method = {"blockChanged", "sectionLightChanged"}, at = @At("RETURN"))
	private void magnesium$list(CallbackInfo ci) {
		if (magnesium$listed || !magnesium$hasChanges() || !(playerProvider instanceof ChangedChunk.Collector chunks)) return;
		magnesium$listed = true;
		chunks.magnesium$changed((ChunkHolder) (Object) this);
	}

	@Override
	public boolean magnesium$hasChanges() {
		return hasChangedSections || !skyChangedLightSectionFilter.isEmpty() || !blockChangedLightSectionFilter.isEmpty();
	}

	@Override
	public void magnesium$forget() {
		magnesium$listed = false;
	}
}
