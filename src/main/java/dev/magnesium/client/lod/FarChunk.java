package dev.magnesium.client.lod;

/**
 * Un chunk ridotto a poche colonne: altezza e colore.
 *
 * @param step lato in blocchi di ogni colonna: 1, 2, 4, 8 o 16
 * @param real preso da un chunk vero e non calcolato dal seme del mondo
 * @param sides il colore dei lati del blocco in cima a ogni colonna; null nei dati salvati da versioni vecchie
 */
record FarChunk(int step, boolean real, short[] heights, int[] colors, int[] sides) {
	static final short NOTHING = Short.MIN_VALUE;

	int side() {
		return 16 / step;
	}

	int sideColor(int i) {
		return sides == null ? colors[i] : sides[i];
	}
}
