package dev.magnesium.mixin.client;

import dev.magnesium.client.CullState;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BlockEntity.class)
public abstract class BlockEntityMixin implements CullState {
	@Unique
	private long magnesium$visibleUntil = System.nanoTime();

	@Override
	public long magnesium$getVisibleUntil() {
		return magnesium$visibleUntil;
	}

	@Override
	public void magnesium$setVisibleUntil(long nanos) {
		magnesium$visibleUntil = nanos;
	}
}
