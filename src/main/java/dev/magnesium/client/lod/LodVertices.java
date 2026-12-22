package dev.magnesium.client.lod;

import com.google.common.collect.ImmutableMap;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import dev.magnesium.natives.Natives;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.system.MemoryUtil;

/** I vertici del terreno lontano quando lo disegnano gli shader, nel formato di Distant Horizons. */
public final class LodVertices {
	/** Serve a riconoscere le pagine: gli attributi li imposta {@link #setup}. */
	public static final VertexFormat FORMAT = new VertexFormat(ImmutableMap.of("DistantTerrain", new VertexFormatElement(0, VertexFormatElement.Type.UINT, VertexFormatElement.Usage.UV, 4)));
	/** In che formato si costruisce adesso; cambia solo quando si ricrea tutto il terreno lontano. */
	static volatile boolean forShaders;

	private LodVertices() {
	}

	/** Senza shader: 12 byte invece dei 32 di Minecraft. */
	public static final VertexFormat PLAIN = new VertexFormat(ImmutableMap.of("DistantTerrainPlain", new VertexFormatElement(0, VertexFormatElement.Type.UINT, VertexFormatElement.Usage.UV, 3)));
	/** Passi per blocco: le caselle vicine stanno in 1024 blocchi, i pezzi dell'orizzonte in 12288. */
	static final float NEAR_SCALE = 60, FAR_SCALE = 5;

	public static boolean isOurs(VertexFormat format) {
		return format == FORMAT || format == PLAIN;
	}

	/** Per gli shader vPosition, iris_color e irisExtra, come li lega Iris; altrimenti Position e Color. */
	public static void setup(VertexFormat format) {
		GlStateManager._enableVertexAttribArray(0);
		GlStateManager._enableVertexAttribArray(1);
		if (format == PLAIN) {
			GlStateManager._vertexAttribPointer(0, 3, GL11C.GL_UNSIGNED_SHORT, false, 12, 0);
			GlStateManager._vertexAttribPointer(1, 4, GL11C.GL_UNSIGNED_BYTE, true, 12, 8);
			return;
		}
		GlStateManager._vertexAttribIPointer(0, 4, GL11C.GL_UNSIGNED_SHORT, 16, 0);
		GlStateManager._vertexAttribPointer(1, 4, GL11C.GL_UNSIGNED_BYTE, true, 16, 8);
		GlStateManager._enableVertexAttribArray(2);
		GlStateManager._vertexAttribIPointer(2, 4, GL11C.GL_UNSIGNED_BYTE, 16, 12);
	}

	/** Quello che nel formato compatto manca perche' e' uguale ovunque: UV0, UV2 (luce del cielo piena) e Normal. */
	static void constants() {
		GL20C.glVertexAttrib2f(2, 0.5F, 0.5F);
		GL30C.glVertexAttribI2i(3, 0, 240);
		GL20C.glVertexAttrib3f(4, 0, 1, 0);
	}

	static VertexFormat format() {
		return forShaders ? FORMAT : PLAIN;
	}

	/** Da un thread in secondo piano: dai vertici di Minecraft al formato giusto. */
	static long convert(long vertices, int count, float scale) {
		long out = MemoryUtil.nmemAllocChecked(Math.max(16, count * (forShaders ? 16L : 12L)));
		Natives.lodVertices(vertices, count, out, forShaders ? 0 : scale);
		MemoryUtil.nmemFree(vertices);
		return out;
	}
}
