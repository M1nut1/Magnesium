package dev.magnesium.client.options;

/** Un valore che insegue il suo obiettivo, alla stessa velocita' a 60 e a 600 FPS. */
final class Motion {
	private final float speed;
	float value, target;

	/** @param speed quanto in fretta: con 15 arriva al 95% in un quinto di secondo */
	Motion(float start, float speed) {
		value = target = start;
		this.speed = speed;
	}

	float step(float seconds) {
		value += (target - value) * (1 - (float) Math.exp(-seconds * speed));
		if (Math.abs(target - value) < 0.002F) value = target;
		return value;
	}

	float to(float newTarget, float seconds) {
		target = newTarget;
		return step(seconds);
	}

	void jump(float newValue) {
		value = target = newValue;
	}
}
