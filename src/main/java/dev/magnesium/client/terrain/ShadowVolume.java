package dev.magnesium.client.terrain;

/** Aggiunta alle forme di Iris che decidono cosa puo' fare ombra, per provarle tutte insieme in Rust. */
public interface ShadowVolume {
	/** 4 numeri e fino a 13 piani. */
	int BYTES = 16 + 13 * 16;

	/** Scrive: distanza massima, distanza entro cui si vede sempre (-1 = mai), numero di piani, 0, piani. */
	void magnesium$write(long address);

	static void write(long address, double outer, double inner, int planes) {
		org.lwjgl.system.MemoryUtil.memPutFloat(address, (float) outer);
		org.lwjgl.system.MemoryUtil.memPutFloat(address + 4, (float) inner);
		org.lwjgl.system.MemoryUtil.memPutFloat(address + 8, planes);
		org.lwjgl.system.MemoryUtil.memPutFloat(address + 12, 0);
	}
}
