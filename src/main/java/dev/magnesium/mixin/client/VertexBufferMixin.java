package dev.magnesium.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexBuffer;
import dev.magnesium.client.terrain.PreparedLayer;
import dev.magnesium.client.terrain.SectionTable;
import dev.magnesium.client.terrain.TerrainArena;
import dev.magnesium.client.terrain.TerrainBuffer;
import dev.magnesium.client.terrain.TerrainSection;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VertexBuffer.class)
public abstract class VertexBufferMixin implements TerrainBuffer {
	/** E' l'oggetto mutabile della sezione, quindi segue i suoi spostamenti. */
	@Unique
	private BlockPos magnesium$origin;
	@Unique
	private int magnesium$layer;
	@Unique
	private TerrainSection magnesium$owner;
	@Unique
	private TerrainArena.Allocation magnesium$allocation;

	@Shadow
	private int vertexBufferId;
	@Shadow
	private int indexBufferId;
	@Shadow
	private int arrayObjectId;

	@Shadow
	public abstract boolean isInvalid();

	@Shadow
	public abstract void bind();

	@WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/GlStateManager;_glGenBuffers()I", remap = false))
	private int magnesium$lazyBuffer(Operation<Integer> original) {
		return TerrainArena.creatingSections ? 0 : original.call();
	}

	@WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/GlStateManager;_glGenVertexArrays()I", remap = false))
	private int magnesium$lazyArray(Operation<Integer> original) {
		return TerrainArena.creatingSections ? 0 : original.call();
	}

	@Unique
	private void magnesium$create() {
		if (arrayObjectId != 0) return;
		vertexBufferId = GlStateManager._glGenBuffers();
		indexBufferId = GlStateManager._glGenBuffers();
		arrayObjectId = GlStateManager._glGenVertexArrays();
	}

	/** Prima di caricare una sezione vanilla attacca il buffer, ma se va nell'arena non servira' mai. */
	@Inject(method = "bind", at = @At("HEAD"), cancellable = true)
	private void magnesium$bind(CallbackInfo ci) {
		if (arrayObjectId != 0) return;
		if (magnesium$origin != null) ci.cancel();
		else magnesium$create();
	}

	@Override
	public void magnesium$setOrigin(BlockPos origin, int layer, TerrainSection owner) {
		magnesium$owner = owner;
		magnesium$origin = origin;
		magnesium$layer = layer;
	}

	@Override
	public void magnesium$free() {
		if (magnesium$allocation != null) {
			magnesium$allocation.free();
			magnesium$allocation = null;
			SectionTable.changed(magnesium$owner);
		}
	}

	@Override
	public TerrainArena.Allocation magnesium$getAllocation() {
		return magnesium$allocation;
	}

	@Inject(method = "upload", at = @At("HEAD"), cancellable = true)
	private void magnesium$upload(BufferBuilder.RenderedBuffer data, CallbackInfo ci) {
		if (magnesium$origin == null || isInvalid()) return;
		if (data.drawState().indexOnly()) {
			if (magnesium$allocation == null || !magnesium$allocation.uploadIndices(data)) {
				magnesium$useVanilla();
				return;
			}
		} else {
			magnesium$free();
			PreparedLayer layer = magnesium$prepare(data);
			if (layer == null) {
				magnesium$useVanilla();
				return;
			}
			magnesium$allocation = TerrainArena.upload(layer);
		SectionTable.changed(magnesium$owner);
		}
		data.release();
		ci.cancel();
	}

	@Override
	public PreparedLayer magnesium$prepare(BufferBuilder.RenderedBuffer data) {
		return magnesium$origin == null || !TerrainArena.enabled ? null : PreparedLayer.of(data, magnesium$origin, magnesium$layer);
	}

	@Override
	public void magnesium$accept(PreparedLayer layer) {
		if (isInvalid()) {
			layer.free();
			return;
		}
		magnesium$free();
		magnesium$allocation = TerrainArena.upload(layer);
		SectionTable.changed(magnesium$owner);
	}

	@Unique
	private void magnesium$useVanilla() {
		if (arrayObjectId == 0) {
			magnesium$create();
			bind();
		}
	}

	@Inject(method = "close", at = @At("HEAD"), cancellable = true)
	private void magnesium$close(CallbackInfo ci) {
		magnesium$free();
		// Mai creato: non c'e' niente da cancellare
		if (arrayObjectId == 0) {
			vertexBufferId = indexBufferId = arrayObjectId = -1;
			ci.cancel();
		}
	}
}
