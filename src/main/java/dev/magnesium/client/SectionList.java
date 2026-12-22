package dev.magnesium.client;

import dev.magnesium.client.terrain.TerrainSection;
import dev.magnesium.natives.Natives;
import net.minecraft.core.BlockPos;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Le sezioni raggiungibili dalla telecamera, come in vanilla, piu' una copia compatta delle loro posizioni.
 * Cosi' decidere quali sono in vista e' un solo ciclo in Rust invece di migliaia di salti in memoria.
 */
public final class SectionList<E> extends LinkedHashSet<E> {
	private static final long FRUSTUM = MemoryUtil.nmemAllocChecked(24 + 96);
	private static long visible;
	private static int visibleCapacity;

	private final List<E> order = new ArrayList<>();
	private ByteBuffer origins = allocate(1024);

	public SectionList(int size) {
		super(size);
	}

	private static ByteBuffer allocate(int sections) {
		return ByteBuffer.allocateDirect((sections + 7 & ~7) * 24).order(ByteOrder.nativeOrder());
	}

	@Override
	public boolean add(E section) {
		if (!super.add(section)) return false;
		// Gruppi di 8: prima le x, poi le y, poi le z
		int i = (order.size() >> 3) * 192 + (order.size() & 7) * 8;
		if (i + 136 > origins.capacity()) {
			ByteBuffer larger = allocate(order.size() * 2);
			larger.put(0, origins, 0, origins.capacity());
			origins = larger;
		}
		BlockPos origin = ((TerrainSection.Holder) section).magnesium$getChunk().getOrigin();
		origins.putDouble(i, origin.getX()).putDouble(i + 64, origin.getY()).putDouble(i + 128, origin.getZ());
		order.add(section);
		return true;
	}

	/** Solo dal thread di rendering. La matrice e' proiezione per vista. */
	public void cull(Matrix4f m, double camX, double camY, double camZ, List<? super E> result) {
		int count = order.size();
		if (visibleCapacity < count + 8) {
			MemoryUtil.nmemFree(visible);
			visibleCapacity = count * 2 + 8;
			visible = MemoryUtil.nmemAllocChecked(visibleCapacity * 4L);
		}
		MemoryUtil.memPutDouble(FRUSTUM, camX);
		MemoryUtil.memPutDouble(FRUSTUM + 8, camY);
		MemoryUtil.memPutDouble(FRUSTUM + 16, camZ);
		// Come FrustumIntersection.set, senza normalizzare
		plane(0, m.m03() + m.m00(), m.m13() + m.m10(), m.m23() + m.m20(), m.m33() + m.m30());
		plane(1, m.m03() - m.m00(), m.m13() - m.m10(), m.m23() - m.m20(), m.m33() - m.m30());
		plane(2, m.m03() + m.m01(), m.m13() + m.m11(), m.m23() + m.m21(), m.m33() + m.m31());
		plane(3, m.m03() - m.m01(), m.m13() - m.m11(), m.m23() - m.m21(), m.m33() - m.m31());
		plane(4, m.m03() + m.m02(), m.m13() + m.m12(), m.m23() + m.m22(), m.m33() + m.m32());
		plane(5, m.m03() - m.m02(), m.m13() - m.m12(), m.m23() - m.m22(), m.m33() - m.m32());
		int found = Natives.cullSections(MemoryUtil.memAddress(origins, 0), count, FRUSTUM, visible);
		for (int i = 0; i < found; i++) result.add(order.get(MemoryUtil.memGetInt(visible + i * 4L)));
	}

	private static void plane(int i, float a, float b, float c, float d) {
		long p = FRUSTUM + 24 + i * 16L;
		MemoryUtil.memPutFloat(p, a);
		MemoryUtil.memPutFloat(p + 4, b);
		MemoryUtil.memPutFloat(p + 8, c);
		MemoryUtil.memPutFloat(p + 12, d);
	}
}
