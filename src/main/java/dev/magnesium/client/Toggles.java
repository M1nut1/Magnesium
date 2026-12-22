package dev.magnesium.client;

/** Interruttore generale usato da /magnesium bench per confrontare con vanilla senza riavviare. */
public final class Toggles {
	public static boolean enabled = true;

	/** C'e' uno shader pack attivo nel motore interno: cambia formato dei vertici, programmi e texture. */
	public static boolean shaders;

	/** Le scorciatoie che danno per scontato il disegno normale di Minecraft. */
	public static boolean plain() {
		return enabled && !shaders;
	}

	private Toggles() {
	}
}
