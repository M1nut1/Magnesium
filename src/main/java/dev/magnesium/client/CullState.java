package dev.magnesium.client;

/** Aggiunta a Entity e BlockEntity: fino a quando l'ultimo esito "visibile" resta valido (System.nanoTime). */
public interface CullState {
	long magnesium$getVisibleUntil();

	void magnesium$setVisibleUntil(long nanos);
}
