package dev.magnesium.common;

import java.util.function.LongPredicate;

/** La zona in cui il mondo e' attivo: quali chunk ne fanno parte e quante volte e' cambiata. */
public interface TickRange {
	int magnesium$version();

	/** Per gli elenchi di eventi programmati del server. */
	interface User {
		void magnesium$setRange(LongPredicate active, TickRange range);
	}
}
