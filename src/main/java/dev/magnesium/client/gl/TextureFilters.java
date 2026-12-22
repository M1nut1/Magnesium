package dev.magnesium.client.gl;

import dev.magnesium.client.Toggles;
import dev.magnesium.shaders.gl.IrisRenderSystem;
import dev.magnesium.startup.ShaderEngine;

import java.util.Arrays;

/**
 * Vanilla reimposta i filtri di una texture ogni volta che la usa, e due volte per ogni pezzo di texture animata.
 * Qui si ricorda l'ultimo valore di ogni texture e si salta la chiamata quando non cambia niente.
 */
public final class TextureFilters {
	/** Il framebuffer su cui si disegna, come lo ha impostato l'ultimo GlStateManager._glBindFramebuffer. */
	public static int drawFramebuffer;
	public static boolean trackingFramebuffer;

	private static final int MAG_FILTER = 10240, MIN_FILTER = 10241;
	private static int[] mag = new int[1024], min = new int[1024];

	private static final int[] BOUND = new int[32];

	private TextureFilters() {
	}

	public static void bind(int unit, int texture) {
		if (unit >= 0 && unit < BOUND.length) BOUND[unit] = texture;
	}

	public static int boundTexture(int unit) {
		return unit >= 0 && unit < BOUND.length ? BOUND[unit] : 0;
	}

	/** @return true se il driver ha gia' questo valore */
	public static boolean isRedundant(int target, int name, int value, int texture) {
		if (target != 3553 || name != MAG_FILTER && name != MIN_FILTER || texture <= 0) return false;
		if (texture >= mag.length) {
			int size = Math.max(texture + 1, mag.length * 2);
			mag = Arrays.copyOf(mag, size);
			min = Arrays.copyOf(min, size);
		}
		int[] values = name == MAG_FILTER ? mag : min;
		if (values[texture] == value) return Toggles.plain();
		values[texture] = value;
		return false;
	}

	/** Gli shader cambiano i filtri per conto loro: quando si accendono o si spengono non si sa piu' niente. */
	public static void forgetAll() {
		Arrays.fill(mag, 0);
		Arrays.fill(min, 0);
	}

	/** Il numero di una texture cancellata viene riusato per una nuova, che riparte dai valori del driver. */
	public static void forget(int texture) {
		if (ShaderEngine.ENABLED) IrisRenderSystem.forgetTexture(texture);
		for (int unit = 0; unit < BOUND.length; unit++) if (BOUND[unit] == texture) BOUND[unit] = 0;
		if (texture > 0 && texture < mag.length) mag[texture] = min[texture] = 0;
	}

	// Parametri di caricamento, ricordati solo mentre si aggiornano le texture animate
	private static final int[] STORE = new int[4];
	private static boolean uploading;

	public static void beginUploads() {
		Arrays.fill(STORE, -1);
		uploading = true;
	}

	public static void endUploads() {
		uploading = false;
	}

	public static boolean isStoreRedundant(int name, int value) {
		if (!uploading) return false;
		int i = switch (name) {
			case 3314 -> 0;
			case 3315 -> 1;
			case 3316 -> 2;
			case 3317 -> 3;
			default -> -1;
		};
		if (i < 0) return false;
		if (STORE[i] == value) return Toggles.plain();
		STORE[i] = value;
		return false;
	}
}
