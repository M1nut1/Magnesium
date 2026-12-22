package dev.magnesium.common;

/** Sempre acceso; serve alle prove per confrontare il tick con e senza modifiche nella stessa partita. */
public final class ServerToggles {
	public static volatile boolean enabled = true;

	private ServerToggles() {
	}
}
