package dev.magnesium.common;

/** Passa da PlayerList a ServerPlayer se il giocatore che entra ha gia' una posizione salvata. Solo thread del server. */
public final class LoginSpawn {
	public static boolean saved, skipped;

	private LoginSpawn() {
	}
}
