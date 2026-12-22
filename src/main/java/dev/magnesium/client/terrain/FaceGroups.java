package dev.magnesium.client.terrain;

import dev.magnesium.natives.Natives;
import org.lwjgl.system.MemoryUtil;

/**
 * Come sono divisi i quad di una mesh: prima quelli rivolti in giu', poi ovest, nord, su, storti, sud, est.
 * Se la telecamera sta dietro a tutte le facce di un gruppo la scheda video le scarterebbe una per una:
 * tanto vale non mandargliele.
 */
public final class FaceGroups {
	private static final int INFO_BYTES = 7 * 8 + 4;

	/** Inizio di ogni gruppo, in quad; l'ottavo numero e' la fine. */
	private final int[] starts = new int[8];
	private final float[] planes = new float[7];
	/** Qualche vertice riceve luce dal cielo. */
	boolean skyLit;

	private FaceGroups() {
	}

	/** Da qualsiasi thread. Copia i vertici in `out`, spostati e ordinati; serve un byte in piu' per quad. */
	public static FaceGroups sort(long vertices, int count, float x, float y, float z, long out, int stride) {
		long info = MemoryUtil.nmemAllocChecked(INFO_BYTES);
		Natives.sortFaces(vertices, count, x, y, z, out, info, stride);
		FaceGroups groups = new FaceGroups();
		for (int i = 0; i < 7; i++) {
			groups.starts[i + 1] = groups.starts[i] + MemoryUtil.memGetInt(info + i * 4L);
			groups.planes[i] = MemoryUtil.memGetFloat(info + 28 + i * 4L);
		}
		groups.skyLit = MemoryUtil.memGetInt(info + 56) != 0;
		MemoryUtil.nmemFree(info);
		return groups;
	}

	/** Per draws.rs: 8 inizi e 7 piani. */
	void write(long address) {
		for (int i = 0; i < 8; i++) MemoryUtil.memPutInt(address + i * 4L, starts[i]);
		for (int i = 0; i < 7; i++) MemoryUtil.memPutFloat(address + 32 + i * 4L, planes[i]);
	}

	/**
	 * Aggiunge solo i gruppi che si possono vedere; quelli vicini in memoria diventano un comando solo.
	 *
	 * @param x telecamera, nelle stesse coordinate dei vertici
	 * @param margin quanto la telecamera puo' ancora spostarsi prima che l'elenco venga rifatto
	 */
	public void draw(DrawList list, int firstVertex, double x, double y, double z, double margin) {
		int from = 0, to = 0;
		for (int i = 0; i < 7; i++) {
			int start = starts[i], end = starts[i + 1];
			if (start == end) continue;
			boolean visible = switch (i) {
				case 0 -> y - margin < planes[i];
				case 1 -> x - margin < planes[i];
				case 2 -> z - margin < planes[i];
				case 3 -> y + margin > planes[i];
				case 5 -> z + margin > planes[i];
				case 6 -> x + margin > planes[i];
				default -> true;
			};
			if (!visible) continue;
			if (to != start) {
				if (to > from) list.add(to - from, 0, firstVertex + from * 4);
				from = start;
			}
			to = end;
		}
		if (to > from) list.add(to - from, 0, firstVertex + from * 4);
	}
}
